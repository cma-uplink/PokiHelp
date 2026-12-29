package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.BATTLE_DATA_LINK_LABEL
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.LiveSourceLines
import app.pokihelp.core.data.meta.liveSourceLines
import app.pokihelp.core.data.meta.safeLink
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.usageRegulationNote
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

/**
 * The line a data source gets: [source] ("Smogon · Reg M-C · Nov 2026"). When the data is another regulation's than the one
 * picked, the regulation note leads ("Usage from Reg M-C. … · Smogon …") and [warn] is true, so a cut-off line still says it.
 */
fun sourceLineText(source: String, dataRegulation: String?, selectedRegulation: String?): Pair<String, Boolean> {
    val note = if (dataRegulation != null && selectedRegulation != null) usageRegulationNote(dataRegulation, selectedRegulation) else null
    return if (note == null) source to false else "$note · $source" to true
}

/**
 * Only the closed, plain source label ("Smogon · Reg M-C") is a caption. A regulation warning and anything opened are text the
 * player has to read, so they keep the 14sp body size.
 */
internal fun sourceTextIsBody(warn: Boolean, open: Boolean, live: Boolean = false): Boolean = !live && (warn || open)

/** "Doubles" or "Singles" for the app's battle format; null where a screen is outside it (the live line then shows only the date). */
val LocalFormatName = staticCompositionLocalOf<String?> { null }

/**
 * Where a source line sits. [Inline] is the line as it always was, under a control or a card header. [Footer] (UI audit A4/A8)
 * is the quiet end of a tab or screen: a hairline above, a little air, and the same words, so the answer comes first and the
 * credit is said once at the bottom. The credit text itself never changes.
 */
enum class SourceLineStyle { Inline, Footer }

/** A footer line's chrome: a 1dp outlineVariant hairline and [FOOTER_TOP] of air above the line. */
internal val FOOTER_TOP = 8.dp

@Composable
private fun FooterChrome(style: SourceLineStyle, modifier: Modifier, content: @Composable (Modifier) -> Unit) {
    if (style == SourceLineStyle.Inline) { content(modifier); return }
    Column(modifier.fillMaxWidth().padding(top = FOOTER_TOP)) {
        PixelDivider()
        content(Modifier.padding(top = 4.dp))
    }
}

/**
 * [DataSourceLine] as a quiet footer ([SourceLineStyle.Footer]): put it last on a tab or screen, once. Same arguments and
 * the same words as the inline line.
 */
@Composable
fun DataSourceFooter(
    source: String, dataRegulation: String?, selectedRegulation: String?, modifier: Modifier = Modifier, url: String? = null,
    collapsed: String? = null, details: List<String> = emptyList(), label: String? = null, format: String? = LocalFormatName.current,
) = DataSourceLine(source, dataRegulation, selectedRegulation, modifier, url, collapsed, details, label, format, style = SourceLineStyle.Footer)

/** The live data's [LinkedSource]: the credit, the format and the date; TalkBack hears both and [BATTLE_DATA_LINK_LABEL]. */
@Composable
internal fun LiveSourceBlock(lines: LiveSourceLines, modifier: Modifier = Modifier, stacked: Boolean = false) =
    LinkedSource("${lines.credit} · ${lines.detail}", "${lines.credit}, ${lines.detail}", safeLink(BATTLE_DATA_SITE), BATTLE_DATA_LINK_LABEL, modifier, if (stacked) lines else null)

/**
 * The footer data line (A9-14): the arrow that says it opens a website, then [text], underlined, on one line drawn 24dp high in a
 * 48dp target. The whole line is one [link]. A narrow phone wraps it, so the date is never cut off.
 */
@Composable
internal fun LinkedSource(text: String, spoken: String, link: String?, linkLabel: String, modifier: Modifier = Modifier, stacked: LiveSourceLines? = null) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val uri = LocalUriHandler.current
    var textPx by remember { mutableIntStateOf(0) } // two lines take their own height, so they never touch the line below
    Row(
        modifier.fillMaxWidth().drawnHeight(maxOf(24.dp, with(LocalDensity.current) { textPx.toDp() })).heightIn(min = 48.dp)
            .then(if (link != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = linkLabel) { runCatching { uri.openUri(link) } } else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PixelGlyph(Glyphs.external, tint = soft)
        val underlined = SpanStyle(textDecoration = TextDecoration.Underline)
        val shown = buildAnnotatedString {
            withStyle(underlined) { append(stacked?.credit ?: text) }
            if (stacked != null) append("\n${stacked.detail}")
        }
        Text(shown, Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = soft, onTextLayout = { textPx = it.size.height })
    }
}

/**
 * One caption line for [sourceLineText] with a warning glyph when [warn]. A tap opens the whole text and the [details] (the
 * wrapped text is the same words); [collapsed] is a shorter form of the source for the closed line. [url] is a separate
 * link ([label] names it for TalkBack): the whole line when it cannot open, else "Source" in the open state.
 */
@Composable
fun DataSourceLine(
    source: String, dataRegulation: String?, selectedRegulation: String?, modifier: Modifier = Modifier, url: String? = null,
    collapsed: String? = null, details: List<String> = emptyList(), label: String? = null, format: String? = LocalFormatName.current,
    style: SourceLineStyle = SourceLineStyle.Inline,
) = FooterChrome(style, modifier) { m -> SourceLineBody(source, dataRegulation, selectedRegulation, m, url, collapsed, details, label, format) }

@Composable
private fun SourceLineBody(
    source: String, dataRegulation: String?, selectedRegulation: String?, modifier: Modifier, url: String?,
    collapsed: String?, details: List<String>, label: String?, format: String?,
) {
    // Live data is the credit link plus its own second line; the separate "Source" link goes (the block is the link).
    liveSourceLines(source, format)?.let { LiveSourceBlock(it, modifier); return }
    val (text, warn) = sourceLineText(source, dataRegulation, selectedRegulation)
    val shown = if (warn) text else collapsed ?: text
    val expandable = warn || details.isNotEmpty() || shown != text
    var open by rememberSaveable(text) { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    val link = safeLink(url)
    val uri = LocalUriHandler.current
    // Nothing to open but the site itself: the same one-line link as the live data's.
    if (link != null && !expandable) { LinkedSource(text, text, link, if (label == null) "Open the source" else "Open the source: $label", modifier); return }
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp).then(
                    if (expandable) Modifier.pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide source details" else "Show source details") { open = !open }
                        .semantics(mergeDescendants = true) { stateDescription = if (open) "Details shown" else "Details hidden" }
                    else Modifier,
                ),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Wave 3 item 7: the status set's amber "!" for a warning, a muted info glyph otherwise (never the gold triangle or the blue circle).
                app.pokihelp.core.designsystem.art.PixelImage(if (warn) Glyphs.watch.icon else Glyphs.info.icon, 16.dp, null, tint = if (warn) MaterialTheme.pokiColors.warning else c.onSurfaceVariant)
                Text(
                    if (open) text else shown, Modifier.weight(1f, fill = false),
                    style = if (sourceTextIsBody(warn, open)) MaterialTheme.pokiType.body else MaterialTheme.pokiType.caption, color = c.onSurfaceVariant,
                    maxLines = if (open || !expandable) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis,
                )
                if (expandable) PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null, size = 16.dp, tint = c.onSurfaceVariant)
            }
            if (link != null && open) Box(
                Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = if (label == null) "Open the source" else "Open the source: $label") { runCatching { uri.openUri(link) } },
                contentAlignment = Alignment.Center,
            ) { Text("Source", style = MaterialTheme.pokiType.caption, color = c.primary, textDecoration = TextDecoration.Underline) }
        }
        // Start inset = the 16dp glyph plus its 8dp gap, so the details line up under the text.
        if (open && details.isNotEmpty()) Column(Modifier.padding(start = 24.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            details.forEach { Text(it, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant) }
        }
    }
}
