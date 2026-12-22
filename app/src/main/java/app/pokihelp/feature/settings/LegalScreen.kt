package app.pokihelp.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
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

@Composable
fun LegalContent(blocks: List<LegalBlock>, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier, contentPadding = PaddingValues(horizontal = screenPadding(), vertical = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        items(blocks) { b ->
            when (b) {
                is LegalBlock.Heading -> Text(
                    b.text, Modifier.semantics { heading() }.padding(top = if (b.level > 1) Spacing.sm else 0.dp),
                    style = if (b.level == 1) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                )
                is LegalBlock.Paragraph -> LegalText(b.text)
                is LegalBlock.Bullet -> Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("•", style = MaterialTheme.typography.bodyMedium)
                    LegalText(b.text)
                }
            }
        }
    }
}

/** A Settings → About row that opens a legal page; the whole row is the 48dp touch target. */
@Composable
fun LegalRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = screenPadding(), vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val LINK = Regex("https://\\S+")

/** Body text; a web address in it is underlined and the whole line opens it in the browser, as other external links do. */
@Composable
private fun LegalText(text: String) {
    val link = LINK.find(text)
    if (link == null) { Text(text, style = MaterialTheme.typography.bodyMedium); return }
    val uri = LocalUriHandler.current
    val shown = buildAnnotatedString {
        append(text.substring(0, link.range.first))
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)) { append(link.value) }
        append(text.substring(link.range.last + 1))
    }
    Text(
        shown, Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open ${link.value}") { runCatching { uri.openUri(link.value) } },
        style = MaterialTheme.typography.bodyMedium,
    )
}
