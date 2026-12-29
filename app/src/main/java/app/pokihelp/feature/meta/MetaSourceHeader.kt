package app.pokihelp.feature.meta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.safeLink
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.datastatus.DataStatusLink
import app.pokihelp.feature.pro.sourceNote
import app.pokihelp.feature.pro.usageSourceText

const val ABOUT_DATA = "About this data"
const val OPEN_SOURCE = "Open the source"
const val CHECK_DATA = "Check for new meta data"
/** The fold at the end of the sheet that keeps the longer notes. */
const val MORE_NOTES = "More about these numbers"
const val LIVE_USAGE_MEANS = "Percentages are not available"

/**
 * What "About this data" shows: the source, its date and link ([label] names it when spoken), what each number means in a few words
 * ([means]), and the longer [notes] behind an arrow.
 */
internal data class SourceInfo(
    val source: String, val updated: String?, val url: String?, val label: String, val means: List<Pair<String, String>>, val notes: List<String> = emptyList(),
)

private fun rankMeans(doubles: Boolean) = "Rank" to "Place in the ${if (doubles) "Doubles" else "Singles"} list"

/** Smogon's or the sample's usage; [extra] notes come last. Null without a file. */
internal fun usageInfo(s: MetaState, extra: List<String> = emptyList()): SourceInfo? {
    val f = s.format ?: return null
    val file = s.file ?: return null
    val full = usageSourceText(file.label, f)
    return SourceInfo(
        full, dateText(file.generatedAt), file.sourceUrl, file.label,
        listOf("Usage" to "Share of teams that have it", "Change" to "Points since last month", rankMeans(s.doubles)),
        listOfNotNull(sourceNote(full), LADDER_NOTE, s.regulationNote) + extra,
    )
}

/** Live ranks built on [updated]; [since] is the day their changes count from, null while there is none. */
internal fun liveInfo(updated: String, doubles: Boolean, since: String?, extra: List<String> = emptyList()): SourceInfo = SourceInfo(
    BATTLE_DATA_NAME, dateText(updated), BATTLE_DATA_SITE, BATTLE_DATA_NAME,
    listOf("Usage" to LIVE_USAGE_MEANS, "Change" to (since?.let { "Places since ${dateText(it)}" } ?: "Places, after 7 days of ranks"), rankMeans(doubles)),
    listOf(RANK_ONLY_NOTE) + extra,
)

internal fun tournamentInfo(file: TournamentFile, events: Int, hidden: String? = null): SourceInfo = SourceInfo(
    "${file.source} · ${file.regulation}", dateText(file.generatedAt), file.sourceUrl, file.label,
    listOf("Teams" to "Top 8 of $events ${if (events == 1) "tournament" else "tournaments"}", "Result" to "Place, wins and losses"),
    listOfNotNull(LIBRARY_HELP, SP_NOTE, hidden),
)

/** What a usage tab's "?" opens: the live source while live ranks show, else Smogon or the sample; null without either. */
internal fun usageTabInfo(s: MetaState, notes: List<String>): SourceInfo? = s.live?.let { liveInfo(it.updated, s.doubles, s.liveMovers?.since, notes) } ?: usageInfo(s, notes)

/** A tab's source line and what TalkBack hears for it: live data names the site in full, as its rules ask. */
internal data class SourceWords(val text: String, val spoken: String = text)

internal fun liveWords(updated: String) = "updated ${dateText(updated)}".let { SourceWords("Battle data · $it", "$BATTLE_DATA_CREDIT, $it") }

/** "Smogon · updated 14 Dec 2026", from the file's own label. */
internal fun fileWords(label: String, generatedAt: String) = SourceWords("$label · updated ${dateText(generatedAt)}")

/** Everything about a tab's data (M7): the source and its date, its link, what the numbers mean, the notes, and the check for newer data. */
@Composable
internal fun SourceInfoSheet(info: SourceInfo, checking: Boolean, onCheck: () -> Unit, onDismiss: () -> Unit) {
    val uri = LocalUriHandler.current
    val link = if (info.url == BATTLE_DATA_SITE) info.url else safeLink(info.url) // a file's link must be on a known host; the live site is the app's own
    var more by rememberSaveable { mutableStateOf(false) }
    PixelBottomSheet(onDismiss, title = ABOUT_DATA) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            InfoRow("Source", info.source)
            info.updated?.let { InfoRow("Updated", it) }
            if (link != null) {
                PixelDivider()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button) { runCatching { uri.openUri(link) } }
                        .semantics(mergeDescendants = true) { contentDescription = "$OPEN_SOURCE: ${info.label}" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PixelGlyph(Glyphs.external, height = 14.dp)
                    Text(OPEN_SOURCE, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
                }
            }
            PixelDivider()
            Column(Modifier.padding(vertical = 4.dp)) { info.means.forEach { (label, value) -> InfoRow(label, value) } }
            PixelDivider()
            SectionLabel(MORE_NOTES, Modifier.heightIn(min = 48.dp), open = more, onToggle = { more = !more })
            if (more) Column(Modifier.padding(bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                info.notes.forEach { Body(it) }
                if (!LocalInspectionMode.current) DataStatusLink() // what is live, saved and how old
            }
            PixelButton(CHECK_DATA, onCheck, Modifier.fillMaxWidth().padding(top = 12.dp), style = PixelButtonStyle.Secondary, loading = checking)
        }
    }
}

/** A word and what stands for it, side by side. */
@Composable
private fun InfoRow(label: String, value: String) = Row(
    Modifier.fillMaxWidth().heightIn(min = 28.dp).padding(vertical = 4.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(label, Modifier.width(if (isLargeText()) 84.dp else 64.dp), style = MaterialTheme.pokiType.cardTitle)
    Text(value, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
