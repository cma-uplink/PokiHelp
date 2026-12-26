package app.pokihelp.feature.meta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.LiveSourceLines
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.safeLink
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.HelpQuestion
import app.pokihelp.core.designsystem.components.LiveSourceBlock
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.pro.sourceNote
import app.pokihelp.feature.pro.usageSourceText

/** What "About this data" shows: the full source, every note, the update date, the source link and what to call it when spoken. */
internal data class SourceInfo(val full: String?, val notes: List<String>, val updated: String?, val url: String?, val label: String)

/** Smogon/sample usage: the details today's header opens. [extra] notes (the Watchlist's rule) come last. Null without a file. */
internal fun usageInfo(s: MetaState, extra: List<String> = emptyList()): SourceInfo? {
    val f = s.format ?: return null
    val file = s.file ?: return null
    val full = usageSourceText(file.label, f)
    return SourceInfo(full, listOfNotNull(sourceNote(full), LADDER_NOTE, s.regulationNote) + extra, dateText(file.generatedAt), file.sourceUrl, file.label)
}

/** Live ranks: the rank note only; the date is on the header's second line and the credit block is the link. */
internal fun liveInfo(extra: List<String> = emptyList()): SourceInfo = SourceInfo(null, listOf(RANK_ONLY_NOTE) + extra, null, null, BATTLE_DATA_NAME)

internal fun tournamentInfo(file: TournamentFile, events: Int): SourceInfo = SourceInfo(
    "${file.source} · ${file.regulation} · $events tournaments · top 8 teams", listOf(SP_NOTE), dateText(file.generatedAt), file.sourceUrl, file.label,
)

/**
 * Live header: the credit block (it wraps, and opens their site) beside the info button (Q95). [help] false leaves the button
 * out: UI wave A4 puts the credit at the foot of a Meta tab and the "?" ([MetaHelp]) at its top.
 */
@Composable
internal fun LiveMetaHeader(lines: LiveSourceLines, info: SourceInfo, checking: Boolean, onCheck: () -> Unit, modifier: Modifier = Modifier, help: Boolean = true) {
    var open by rememberSaveable(info.label) { mutableStateOf(false) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LiveSourceBlock(lines, Modifier.weight(1f))
            if (help) HelpQuestion("About this data", { open = true })
        }
        // The credit cannot be replaced while a check runs, so the check says so under it.
        if (checking) Text(
            "Checking…", Modifier.semantics { contentDescription = "Checking for new meta data" },
            style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (open) SourceInfoSheet(info, checking, onCheck) { open = false }
}

/** File header (Smogon, Limitless, Sample): two caption lines beside the info button. Line 1 is the longest of [shorts] that fits. [help]: as for [LiveMetaHeader]. */
@Composable
internal fun FileMetaHeader(
    label: String, shorts: List<String>, second: String?, info: SourceInfo, checking: Boolean, onCheck: () -> Unit, modifier: Modifier = Modifier,
    help: Boolean = true,
) {
    var open by rememberSaveable(info.label, shorts.first()) { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    val caption = MaterialTheme.pokiType.caption
    val measurer = rememberTextMeasurer()
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            if (label == SAMPLE_LABEL) StatusBadge(SAMPLE_LABEL, PixelIcons.info, StatusTone.NEUTRAL)
            else BoxWithConstraints {
                val text = remember(shorts, caption, constraints.maxWidth, measurer) {
                    pickSource(shorts, shorts.map { measurer.measure(it, caption, softWrap = false, maxLines = 1).size.width }, constraints.maxWidth)
                }
                Text(
                    text, Modifier.semantics { contentDescription = shorts.first() }, style = caption, fontWeight = FontWeight.Normal,
                    color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            val line2 = if (checking) "Checking…" else second
            if (line2 != null) Text(
                line2, Modifier.semantics { if (checking) contentDescription = "Checking for new meta data" }, style = caption, fontWeight = FontWeight.Normal,
                color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (help) HelpQuestion("About this data", { open = true })
    }
    if (open) SourceInfoSheet(info, checking, onCheck) { open = false }
}

/** UI wave A4: a Meta tab's "?" at its top, opening "About this data" ([info]: the source, every note, Check data). */
@Composable
internal fun MetaHelp(info: SourceInfo, checking: Boolean, onCheck: () -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable(info.label) { mutableStateOf(false) }
    HelpQuestion("About this data", { open = true }, modifier)
    if (open) SourceInfoSheet(info, checking, onCheck) { open = false }
}

/** Everything the old one-line header opened (full source, notes, date, Check data, Source), now in a sheet. */
@Composable
internal fun SourceInfoSheet(info: SourceInfo, checking: Boolean, onCheck: () -> Unit, onDismiss: () -> Unit) {
    val uri = LocalUriHandler.current
    val link = safeLink(info.url)
    val body = MaterialTheme.pokiType.body
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    PixelBottomSheet(onDismiss, title = "About this data") {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            info.full?.let { Text(it, style = body, color = muted) }
            info.notes.forEach { Text(it, style = body, color = muted) }
            info.updated?.let { Text("Updated $it", style = body, color = muted) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton(
                    if (checking) "Checking" else CHECK_DATA, onCheck, style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh, enabled = !checking,
                    spokenText = if (checking) "Checking for new meta data" else "Check for new meta data",
                )
                if (link != null) PixelButton("Source", { runCatching { uri.openUri(link) }.getOrNull() }, style = PixelButtonStyle.Secondary, spokenText = "Open the source: ${info.label}")
            }
        }
    }
}
