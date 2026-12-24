package app.pokihelp.feature.settings

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding

sealed interface LegalBlock {
    data class Heading(val level: Int, val text: String) : LegalBlock
    data class Paragraph(val text: String) : LegalBlock
    data class Bullet(val text: String) : LegalBlock
}

/** Which page; [asset] is the copy in assets/legal (a test keeps it identical to docs/legal). */
enum class LegalPage(val asset: String) { Terms("legal/terms.md"), Privacy("legal/privacy.md") }

/** Reads the small Markdown subset the legal pages use: "#"/"##" headings, "- " bullets, paragraphs split by blank lines. */
fun parseLegal(md: String): List<LegalBlock> {
    val out = mutableListOf<LegalBlock>()
    val para = mutableListOf<String>()
    fun flush() { if (para.isNotEmpty()) out += LegalBlock.Paragraph(para.joinToString(" ")); para.clear() }
    for (raw in md.lines()) {
        val line = raw.trim()
        when {
            line.isEmpty() -> flush()
            line.startsWith("#") -> {
                flush()
                val level = line.takeWhile { it == '#' }.length
                out += LegalBlock.Heading(level, line.drop(level).trim())
            }
            line.startsWith("- ") -> { flush(); out += LegalBlock.Bullet(line.drop(2).trim()) }
            else -> para += line
        }
    }
    flush()
    return out
}

@Composable
fun LegalScreen(page: LegalPage, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val blocks = remember(page) {
        runCatching { context.assets.open(page.asset).bufferedReader().use { parseLegal(it.readText()) } }
            .getOrElse { listOf(LegalBlock.Paragraph("This page could not be loaded. It is also at https://github.com/cma-uplink/PokiHelp/tree/main/docs/legal")) }
    }
    LegalContent(blocks, modifier)
}

/** The top bar already says Terms or Privacy, so the page's own "#" title is not drawn again. */
internal fun shownLegalBlocks(blocks: List<LegalBlock>): List<LegalBlock> = blocks.filterNot { it is LegalBlock.Heading && it.level == 1 }

/** The "Effective <date>" line is drawn quietly, under the title. */
internal fun isEffectiveLine(text: String): Boolean = text.startsWith("Effective ")

@Composable
fun LegalContent(blocks: List<LegalBlock>, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    LazyColumn(
        modifier, contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = 4.dp, bottom = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(shownLegalBlocks(blocks)) { b ->
            when (b) {
                is LegalBlock.Heading -> Text(
                    b.text, Modifier.semantics { heading() }.padding(top = 12.dp),
                    style = t.textHeading,
                )
                is LegalBlock.Paragraph ->
                    if (isEffectiveLine(b.text)) Text(b.text, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else LegalText(b.text)
                is LegalBlock.Bullet -> Row(Modifier.padding(start = 18.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    // A drawn square (frames 130/131): the pixel font has no "▪", and PixelFontTest checks every literal.
                    Box(Modifier.height(with(LocalDensity.current) { t.textBody.lineHeight.toDp() }), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(5.dp).background(MaterialTheme.colorScheme.onSurface))
                    }
                    LegalText(b.text, Modifier.weight(1f))
                }
            }
        }
    }
}

private val LINK = Regex("https://\\S+")

/** Body text; a web address in it is underlined and the whole line opens it in the browser, as other external links do. */
@Composable
private fun LegalText(text: String, modifier: Modifier = Modifier) {
    val style = MaterialTheme.pokiType.textBody
    val link = LINK.find(text)
    if (link == null) { Text(text, modifier, style = style); return }
    val uri = LocalUriHandler.current
    val shown = buildAnnotatedString {
        append(text.substring(0, link.range.first))
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)) { append(link.value) }
        append(text.substring(link.range.last + 1))
    }
    Text(
        shown, modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Open ${link.value}") { runCatching { uri.openUri(link.value) } },
        style = style,
    )
}
