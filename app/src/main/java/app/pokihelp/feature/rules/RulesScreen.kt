package app.pokihelp.feature.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.ranked.OneLineText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The Rules guide's "?" (spec 13). */
val RULES_HELP = HelpTopic(
    "Rules guide",
    listOf(
        "Short notes on how doubles battles work in Pokémon Champions.",
        "Where Champions changed a number from the main games, the card links to where we checked it.",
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
    HelpInTopBar(RULES_HELP)
    RulesContent(data, rules, file?.checked, usage, users, onOpenPokemon)
}

@Composable
internal fun RulesContent(
    data: GameData?, rules: List<Rule>, checked: String?, usage: BestUsage?, users: Map<String, List<RuleUser>>, onOpenPokemon: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(rules, query, data) { searchRules(rules, query, data) }
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = screenPadding()),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item("search") { PixelSearchBar(query, { query = it }, "Search rules", Modifier.padding(top = Spacing.xs)) }
        // "Used by" reads usage: name it and its date (live: their credit), as every surface does.
        if (usage?.format != null && users.values.any { it.isNotEmpty() }) item("usage") { BestSourceLine(usage) }
        if (rules.isNotEmpty() && shown.isEmpty()) item("none") {
            Text("No rule matches \"${query.trim()}\".", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(shown, key = { it.id }) { r -> RuleCard(r, users[r.id].orEmpty(), onOpenPokemon) }
        if (checked != null) item("checked") {
            Text(
                "Rules checked ${dateText(checked)}", Modifier.padding(bottom = Spacing.xl), style = MaterialTheme.pokiType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One rule: its title (one line), its body, then "Used by" (hidden with no one) and its sources, each on its own row. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleCard(rule: Rule, users: List<RuleUser>, onOpenPokemon: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    PixelCard(Modifier.fillMaxWidth()) {
        OneLineText(rule.title, style = MaterialTheme.pokiType.cardTitle)
        Text(rule.body, style = MaterialTheme.pokiType.body)
        if (users.isNotEmpty()) {
            SectionLabel("Used by")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                users.forEach { u ->
                    val name = displayName(u.species)
                    Box(
                        Modifier.size(48.dp).pixelClickable(role = Role.Button) { onOpenPokemon(u.pageId) },
                        contentAlignment = Alignment.Center,
                    ) {
                        SpriteSlot(u.species.spriteId, u.species.types.firstOrNull() ?: "normal", Sprites.row, contentDescription = name)
                    }
                }
            }
        }
        if (rule.sources.isNotEmpty()) SourceRow(rule.sources)
    }
}

/** "Source: serebii.net · github.com": one line; a tap opens the first link (each site once). */
@Composable
private fun SourceRow(sources: List<String>) {
    val uri = LocalUriHandler.current
    val names = sources.map(::sourceName).distinct()
    Text(
        (if (names.size == 1) "Source: " else "Sources: ") + names.joinToString(" · "),
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}
            .pixelClickable(role = Role.Button) { runCatching { uri.openUri(sources.first()) } }.padding(vertical = Spacing.md),
        style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

private val sampleRules = listOf(
    Rule("tailwind", "Tailwind", "Tailwind doubles the Speed of every Pokémon on your side for 4 turns.", sources = listOf("https://www.serebii.net/attackdex-champions/tailwind.shtml")),
    Rule("stat-points", "Stat Points", "Each Pokémon has {maxSpTotal} SP, at most {maxSpPerStat} in one stat.").filled(Rules(50, 32, 66)),
)

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, heightDp = 900) @Composable private fun RulesNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { RulesContent(null, sampleRules, "2026-12-25", null, emptyMap(), {}) } }
@Preview(showBackground = true, widthDp = 411, backgroundColor = 0xFF121430, heightDp = 900) @Composable private fun RulesDark() =
    PokiHelpTheme(darkTheme = true) { Surface { RulesContent(null, sampleRules, "2026-12-25", null, emptyMap(), {}) } }
