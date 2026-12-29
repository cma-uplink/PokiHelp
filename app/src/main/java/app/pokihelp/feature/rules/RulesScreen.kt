package app.pokihelp.feature.rules

import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.meta.rememberBestUsage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The Rules guide's "?" (spec 13). */
val RULES_HELP = HelpTopic(
    "Rules guide",
    listOf(
        "Short notes on how doubles battles work in Pokémon Champions.",
        "Where Champions changed a number from the main games, the entry links to where we checked it.",
        "Used by: the most used Pokémon whose usual set has that move, ability or item.",
    ),
)

/** Route RULES (spec 13): a searchable list of rule cards, each with the meta Pokémon that use it. Usage is the doubles ladder's. */
@Composable
fun RulesScreen(data: GameData, onOpenPokemon: (String) -> Unit) {
    val context = LocalContext.current
    val file by produceState<RuleFile?>(null, context) {
        value = withContext(Dispatchers.IO) { runCatching { context.assets.open(RULES_ASSET).bufferedReader().use { parseRules(it.readText()) } }.getOrNull() }
    }
    val usage = rememberBestUsage(data, doubles = true, fetch = true)
    val rules = remember(file, data) { file?.rules.orEmpty().map { it.filled(data.rules) } }
    val users by produceState(emptyMap<String, List<RuleUser>>(), rules, usage) {
        value = withContext(Dispatchers.Default) { usersByRule(rules, data, usage?.format) }
    }
    RulesContent(data, rules, file?.checked, usage, users, onOpenPokemon)
}

@Composable
internal fun RulesContent(
    data: GameData?, rules: List<Rule>, checked: String?, usage: BestUsage?, users: Map<String, List<RuleUser>>, onOpenPokemon: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    HelpInTopBar(RULES_HELP)
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<RuleCategory?>(null) }
    var open by rememberSaveable { mutableStateOf(emptyList<String>()) } // the rules whose full text shows
    val shown = remember(rules, query, category, data) { searchRules(rulesIn(rules, category), query, data) }
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Spacing.xs, bottom = Spacing.lg)) {
        item("search") { PixelSearchBar(query, { query = it }, "Search the guide") }
        item("chips") {
            CompactFilterRow(null, RuleCategory.entries.map { c -> FilterOption(c.label, c == category, { category = if (c == category) null else c }) }, single = true, title = "Topics")
        }
        if (rules.isNotEmpty() && shown.isEmpty()) item("none") {
            EmptyState(BittoPose.NoResults, "No rule matches", if (query.isBlank()) "Try another topic" else "Try another word")
        }
        items(shown, key = { it.id }) { r -> RuleEntry(r, users[r.id].orEmpty(), r.id in open, { open = if (r.id in open) open - r.id else open + r.id }, onOpenPokemon) }
        // "Used by" reads usage: name it and its date (live: their credit), as every surface does.
        if (usage?.format != null && users.values.any { it.isNotEmpty() }) item("usage") { BestSourceLine(usage, Modifier.padding(top = Rhythm.block)) }
        if (checked != null) item("checked") {
            Text("Rules checked ${dateText(checked)}", Modifier.padding(top = Spacing.sm), style = MaterialTheme.pokiType.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** One rule, without a box: its title, two or three lines, then "Used by" and its source. The arrow opens the full note where there is more to say. */
@Composable
private fun RuleEntry(rule: Rule, users: List<RuleUser>, open: Boolean, onToggle: () -> Unit, onOpenPokemon: (String) -> Unit) = Column(Modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth().then(
                if (rule.brief != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = if (open) "Show less" else "Show the full note", onClick = onToggle)
                    .semantics(mergeDescendants = true) { stateDescription = if (open) "Open" else "Closed" }
                else Modifier,
            ),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(rule.title, Modifier.weight(1f).semantics { heading() }, style = t.cardTitle)
            if (rule.brief != null) PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = soft)
        }
        Text(if (open || rule.brief == null) rule.body else rule.brief, Modifier.padding(top = 2.dp, bottom = Spacing.sm), style = t.body)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (users.isNotEmpty()) {
                Text("Used by", style = t.caption, color = soft)
                users.forEach { u ->
                    Box(Modifier.pixelClickable(role = Role.Button, onClickLabel = "Open Pokémon") { onOpenPokemon(u.pageId) }) {
                        SpriteSlot(u.species.spriteId, u.species.types.firstOrNull() ?: "normal", USED_BY_SPRITE, contentDescription = displayName(u.species))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            rule.sources.firstOrNull()?.let { SourceMark(it) }
        }
        if (open) rule.sources.drop(1).distinctBy { sourceLabel(it) }.filter { sourceLabel(it) != sourceLabel(rule.sources[0]) }.forEach {
            Row(Modifier.fillMaxWidth().padding(top = Spacing.md), horizontalArrangement = Arrangement.End) { SourceMark(it) }
        }
    }
    PixelDivider()
}

private val USED_BY_SPRITE = 24.dp

/** Where a rule was checked, as a small link at the row's end: what the page holds, read with the site's name. */
@Composable
private fun SourceMark(url: String) {
    val uri = LocalUriHandler.current
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.pixelClickable(role = Role.Button, onClickLabel = "Open the source") { runCatching { uri.openUri(url) } }
            .semantics(mergeDescendants = true) { contentDescription = "Source: ${sourceLabel(url)}, ${sourceName(url)}" },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelGlyph(Glyphs.external, 11.dp, tint = soft)
        Text(sourceLabel(url), style = MaterialTheme.pokiType.caption, color = soft, textDecoration = TextDecoration.Underline, maxLines = 1, softWrap = false)
    }
}

private val sampleRules = listOf(
    Rule("tailwind", "Tailwind", "Tailwind doubles the Speed of every Pokémon on your side for 4 turns.", sources = listOf("https://www.serebii.net/attackdex-champions/tailwind.shtml")),
    Rule("stat-points", "Stat Points", "Each Pokémon has {maxSpTotal} SP, at most {maxSpPerStat} in one stat.").filled(Rules(50, 32, 66)),
)

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, heightDp = 900) @Composable private fun RulesNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { RulesContent(null, sampleRules, "2026-12-25", null, emptyMap(), {}) } }
@Preview(showBackground = true, widthDp = 411, backgroundColor = 0xFF121430, heightDp = 900) @Composable private fun RulesDark() =
    PokiHelpTheme(darkTheme = true) { Surface { RulesContent(null, sampleRules, "2026-12-25", null, emptyMap(), {}) } }
