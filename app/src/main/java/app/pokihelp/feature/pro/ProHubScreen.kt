package app.pokihelp.feature.pro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.ToolTileWide
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.drills.DRILLS_READY
import app.pokihelp.feature.ranked.RANKED_READY
import app.pokihelp.feature.tracker.TRACKER_READY
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.Routes
import app.pokihelp.ui.mayShowPageBeside

/** The hub's flags in one place, so [proHubSections] can be tested with any mix. */
data class ProFlags(val tracker: Boolean = TRACKER_READY, val ranked: Boolean = RANKED_READY, val drills: Boolean = DRILLS_READY)

/** One tile of the hub: its name and one caption of at most 19 letters. [words]: extra search terms. */
enum class ProTool(val title: String, val line: String, val route: String, val words: String = "") {
    CALC("Damage calc", "How much it does", Routes.CALC, "calculator"),
    SPEED("Stat tiers", "Who is faster", Routes.SPEED, "speed tiers"),
    TYPE_CHART("Type chart", "Weak and strong", Routes.TYPE_CHART, "weakness effectiveness"),
    COUNTERS("Counters", "Who beats it", Routes.counters(), "checks threats find by matchup resist"),
    BUILD("Build a team", "From one you like", Routes.build(), "best six 6 around step by step"),
    MY_POKEMON("My Pokémon", "What you own", Routes.COLLECTION, "collection owned"),
    RULES("Rules guide", "Clauses, effects", Routes.RULES, "mechanics status priority weather terrain"),
    TRACKER("Battle tracker", "Notes while playing", Routes.tracker()),
    BOARD("Board", "Two against two", Routes.BOARD, "sandbox doubles field priority turn order"),
    MATCH_LOG("Match log", "Results and goals", Routes.matches(), "season goals wins losses rank"),
    DRILLS("Train", "Quiz and drills", Routes.drills(), "quiz drills practice"),
    GUIDE("Guide", "How to use the app", Routes.GUIDE, "help tour lessons tutorial learn"),
}

data class ProSection(val title: String, val tools: List<ProTool>)

/**
 * Twelve tools (owner 2026-12-30: fewer, each doing its job well). What is part of a bigger tool opens from there: Vs the meta and KO odds
 * from the Calc, Season goals from the match log, the team sheet from its team. A flagged tool shows only when its flag is true.
 */
fun proHubSections(flags: ProFlags = ProFlags()): List<ProSection> = listOf(
    ProSection("Basics", listOf(ProTool.CALC, ProTool.SPEED, ProTool.TYPE_CHART, ProTool.COUNTERS, ProTool.BUILD, ProTool.MY_POKEMON, ProTool.RULES)),
    ProSection("Battle", listOfNotNull(ProTool.TRACKER.takeIf { flags.tracker }, ProTool.BOARD, ProTool.MATCH_LOG.takeIf { flags.ranked })),
    ProSection("Learn", listOfNotNull(ProTool.GUIDE, ProTool.DRILLS.takeIf { flags.drills })),
)

/** What the tool's icon stands for: each tool has its own, and only the damage calc shares its tab's (it is the Calc tab). */
val ProTool.meaning: IconMeaning get() = when (this) {
    ProTool.CALC -> IconMeaning.Calc
    ProTool.SPEED -> IconMeaning.StatTiers
    ProTool.TYPE_CHART -> IconMeaning.TypeChart
    ProTool.COUNTERS -> IconMeaning.Counters
    ProTool.BUILD -> IconMeaning.BestSix
    ProTool.MY_POKEMON -> IconMeaning.Collection
    ProTool.RULES -> IconMeaning.Rules
    ProTool.TRACKER -> IconMeaning.Tracker
    ProTool.BOARD -> IconMeaning.Board
    ProTool.MATCH_LOG -> IconMeaning.MatchLog
    ProTool.DRILLS -> IconMeaning.Train
    ProTool.GUIDE -> IconMeaning.Suggestions
}

/** All tools, route PRO. [onOpen] gets a route (a tab route such as Teams is the shell's to switch to). */
@Composable
fun ProHubScreen(onOpen: (String) -> Unit) = ProHubContent(proHubSections(), onOpen)

@Composable
fun ProHubContent(sections: List<ProSection>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val open = { tool: ProTool -> onOpen(tool.route) }
    val wide = LocalWidthClass.current == WidthClass.Expanded && mayShowPageBeside(LocalWidthClass.current, LocalWindowHeight.current)
    // Large text on a narrow phone needs the whole width for a tool's name.
    val columns = if (isLargeText() && LocalNarrowWindow.current) 1 else 2
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (wide) Spacing.xl else screenPadding()).padding(top = Spacing.xs, bottom = if (wide) Spacing.xl else Spacing.lg)) {
        if (!wide) sections.forEachIndexed { i, s -> ToolSection(s, columns, open, Modifier.padding(top = if (i == 0) Spacing.xs else Rhythm.block)) }
        else {
            // The first group fills four columns; the small ones after it share a line, two columns each.
            sections.firstOrNull()?.let { ToolSection(it, 4, open, Modifier.padding(top = Spacing.xs)) }
            sections.drop(1).chunked(2).forEach { pair ->
                Row(Modifier.padding(top = Rhythm.block), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    pair.forEach { ToolSection(it, 2, open, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** One group: its label over its tiles, [columns] in a row, 8dp apart. */
@Composable
private fun ToolSection(section: ProSection, columns: Int, onOpen: (ProTool) -> Unit, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) {
    SectionLabel(section.title)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        section.tools.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                row.forEach { tool -> ToolTileWide(tool.meaning, tool.title, tool.line, { onOpen(tool) }, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}


@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1400) @Composable private fun ProHubLight() =
    PokiHelpTheme(darkTheme = false) { Surface { ProHubContent(proHubSections(), {}) } }
@Preview(showBackground = true, widthDp = 360, heightDp = 1200) @Composable private fun ProHubCompact() =
    PokiHelpTheme(darkTheme = false) { Surface { ProHubContent(proHubSections(), {}) } }
@Preview(showBackground = true, widthDp = 411, backgroundColor = 0xFF121430, heightDp = 1200) @Composable private fun ProHubDark() =
    PokiHelpTheme(darkTheme = true) { Surface { ProHubContent(proHubSections(), {}) } }
