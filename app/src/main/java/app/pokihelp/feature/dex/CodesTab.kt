package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.data.meta.CodeFile
import app.pokihelp.core.data.meta.GiftCode
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.meta.dateText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The pages the list is checked against, also named in the credits. */
internal val CODE_SITES = listOf(
    "Serebii" to "https://www.serebii.net/pokemonchampions/serialcode.shtml",
    "Gamertag Mythras" to "https://gamertagmythras.com/blog/pokemon-champions/pokemon-champions-mystery-gift-codes",
    "One More Catch" to "https://www.onemorecatch.site/pokemon-champions-mystery-gift-codes-giveaways/",
)
internal const val CODES_HOW = "In the game open Submenu, then Mystery Gift, and paste the code. The reward comes to your Mailbox. Each code works once."

/** The codes for [today]: the ones that end first on top of the active ones, the last ended on top of the expired ones. */
internal fun codeLists(codes: List<GiftCode>, today: LocalDate): Pair<List<GiftCode>, List<GiftCode>> {
    val (active, expired) = codes.partition { it.activeOn(today) }
    return active.sortedWith(compareBy(nullsLast()) { it.endDay }) to expired.sortedWith(compareByDescending(nullsFirst()) { it.endDay })
}

private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val DAY_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

/** "9 Sep to 31 Dec 2026", "Until 31 Dec 2026", "Since 9 Sep 2026"; what is not known is left out. */
internal fun codeDates(c: GiftCode): String {
    val (s, e) = c.startDay to c.endDay
    return when {
        s != null && e != null -> if (s == e) DAY_YEAR.format(e) else "${(if (s.year == e.year) DAY else DAY_YEAR).format(s)} to ${DAY_YEAR.format(e)}"
        e != null -> "Until ${DAY_YEAR.format(e)}"
        s != null -> if (c.over) "From ${DAY_YEAR.format(s)}" else "Since ${DAY_YEAR.format(s)}, no end date given"
        else -> "No dates given"
    }
}

/** What is left of an active code: "113 days left", "Last day"; null without an end day. */
internal fun codeLeft(c: GiftCode, today: LocalDate): String? {
    c.startDay?.let { s -> if (s.isAfter(today)) return ChronoUnit.DAYS.between(today, s).let { if (it == 1L) "Starts tomorrow" else "Starts in $it days" } }
    val n = ChronoUnit.DAYS.between(today, c.endDay ?: return null)
    return when (n) { 0L -> "Last day"; 1L -> "1 day left"; else -> "$n days left" }
}

/** A code that works now and ends within so many days stands out. */
private const val SOON_DAYS = 3L
internal fun codeEndsSoon(c: GiftCode, today: LocalDate): Boolean =
    c.activeOn(today) && c.startDay?.isAfter(today) != true && c.endDay?.let { ChronoUnit.DAYS.between(today, it) in 0..SOON_DAYS } == true

/** The Codes tab: the codes that work now, each with Copy, and under them the ones that ended. */
@Composable
internal fun CodesTab(file: CodeFile?, today: LocalDate, onCopy: (GiftCode) -> Unit, pad: Dp, columns: Int, grid: LazyGridState) {
    val (active, expired) = remember(file, today) { codeLists(file?.codes.orEmpty(), today) }
    fun LazyGridScope.wide(key: String, content: @Composable () -> Unit) = item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = key) { content() }
    LazyVerticalGrid(
        GridCells.Fixed(columns), Modifier.fillMaxSize(), state = grid,
        contentPadding = PaddingValues(horizontal = pad, vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        if (file == null) { wide("none") { EmptyState(BittoPose.NoResults, "No codes here yet", "Go online once and open this page again.") }; return@LazyVerticalGrid }
        wide("active") { SectionLabel("Active") }
        if (active.isEmpty()) wide("noActive") { Text("No code works right now.", Modifier.padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.body) }
        items(active, key = { it.code }, contentType = { "code" }) { c -> CodeRow(c, codeLeft(c, today), onCopy, last = c === active.last(), soon = codeEndsSoon(c, today)) }
        wide("how") { Text(CODES_HOW, Modifier.padding(top = Spacing.sm, bottom = Spacing.md), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (expired.isNotEmpty()) wide("expired") { SectionLabel("Expired") }
        items(expired, key = { it.code }, contentType = { "old" }) { c -> CodeRow(c, null, null, last = c === expired.last()) }
        wide("sources") { CodeSources(file) }
    }
}

/** One code: the code, its reward and its dates; [onCopy] null for one that ended. [soon]: what is left stands out. */
@Composable
private fun CodeRow(c: GiftCode, left: String?, onCopy: ((GiftCode) -> Unit)?, last: Boolean, soon: Boolean = false) = Column {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).padding(vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            // Fixed-width letters tell 0 from O; read out letter by letter.
            Text(c.code, Modifier.semantics { contentDescription = "Code " + c.code.toList().joinToString(" ") }, style = t.cardTitle.copy(fontFamily = FontFamily.Monospace), color = if (onCopy == null) soft else MaterialTheme.colorScheme.onSurface)
            Text(c.reward, style = t.body, color = if (onCopy == null) soft else MaterialTheme.colorScheme.onSurface)
            val warn = if (soon) SpanStyle(color = statusInk(StatusTone.WARN), fontWeight = FontWeight.Bold) else SpanStyle()
            Text(buildAnnotatedString { append(codeDates(c)); if (left != null) { append(" · "); withStyle(warn) { append(left) } } }, style = t.caption, color = soft)
        }
        if (onCopy != null) PixelButton("Copy", { onCopy(c) }, style = PixelButtonStyle.Secondary, spokenText = "Copy the code for ${c.reward}")
    }
    if (!last) PixelDivider()
}

/** Where the list comes from and when it last changed. */
@Composable
private fun CodeSources(file: CodeFile) = Column(Modifier.fillMaxWidth().padding(top = Spacing.md, bottom = Spacing.sm)) {
    val uri = LocalUriHandler.current
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        "Checked every hour. A code is listed when two of these sites name it. Last change: ${dateText(file.generatedAt)}.",
        style = MaterialTheme.pokiType.caption, color = soft,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        CODE_SITES.forEach { (name, url) -> TextLink(name, { runCatching { uri.openUri(url) } }, spoken = "Open $name", atEnd = false) }
    }
}
