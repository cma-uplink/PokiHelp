package app.pokihelp.feature.pro

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.components.PixelDivider
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.ToolTileWide
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.drills.DRILLS_READY
import app.pokihelp.feature.export.SHEET_READY
import app.pokihelp.feature.prep.PREP_READY
import app.pokihelp.feature.ranked.RANKED_READY
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.pixelBorder
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.semantics.contentDescription
import app.pokihelp.feature.tracker.TRACKER_READY
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.LocalWindowHeight
import app.pokihelp.ui.Routes
import app.pokihelp.ui.mayShowPageBeside

/** The hub's flags in one place, so [proHubSections] can be tested with any mix. */
data class ProFlags(
    val tracker: Boolean = TRACKER_READY, val prep: Boolean = PREP_READY,
    val sheet: Boolean = SHEET_READY, val ranked: Boolean = RANKED_READY, val drills: Boolean = DRILLS_READY,
)

/** One tile of the hub: its name and one caption of at most 19 letters. [route] null: Team sheet, which first asks which team. [words]: extra search terms. */
enum class ProTool(val title: String, val line: String, val route: String?, val words: String = "") {
    CALC("Damage calc", "How much it does", Routes.CALC, "calculator"),
    SPEED("Stat tiers", "Who is faster", Routes.SPEED, "speed tiers"),
    TYPE_CHART("Type chart", "Weak and strong", Routes.TYPE_CHART, "weakness effectiveness"),
    COUNTERS("Counters", "Who beats it", Routes.counters(), "checks threats"),
    BUILD("Build a team", "From one you like", Routes.build(), "best six 6 around step by step"),
    MY_POKEMON("My Pokémon", "What you own", Routes.COLLECTION, "collection owned"),
    MATCHUP("Find by matchup", "Answers to a foe", Routes.matchFinder(emptyList()), "resist"),
    RULES("Rules guide", "Clauses, effects", Routes.RULES, "mechanics status priority weather terrain"),
    TRACKER("Battle tracker", "Notes while playing", Routes.tracker()),
    BOARD("Board", "Two against two", Routes.BOARD, "sandbox doubles field priority turn order"),
    OPTIMIZER("Spread optimizer", "SP for your goals", Routes.optimizer()),
    MASS_CALC("Vs the meta", "Test the top 20", Routes.massCalc()),
    KO_ODDS("KO odds", "Hits over two turns", Routes.KO_ODDS),
    TEAM_SHEET("Team sheet", "Print or share", null),
    MATCH_LOG("Match log", "Wins and losses", Routes.matches()),
    SEASONS("Season goals", "How far you are", Routes.SEASONS),
    DRILLS("Train", "Quiz and drills", Routes.drills(), "quiz drills practice"),
    GUIDE("Guide", "How to use the app", Routes.GUIDE, "help tour lessons tutorial learn"),
}

data class ProSection(val title: String, val tools: List<ProTool>)

/** Basics, then (spec 8.1) Battle, Prep, Ranked, Learn; a flagged row shows only when its flag is true, a section with no rows is hidden. */
fun proHubSections(flags: ProFlags = ProFlags()): List<ProSection> = listOf(
    ProSection("Basics", listOf(ProTool.CALC, ProTool.SPEED, ProTool.TYPE_CHART, ProTool.COUNTERS, ProTool.BUILD, ProTool.MY_POKEMON, ProTool.MATCHUP, ProTool.RULES)),
    ProSection("Battle", listOfNotNull(ProTool.TRACKER.takeIf { flags.tracker }, ProTool.BOARD)),
    ProSection(
        "Prep",
        (if (flags.prep) listOf(ProTool.OPTIMIZER, ProTool.MASS_CALC, ProTool.KO_ODDS) else emptyList()) + listOfNotNull(ProTool.TEAM_SHEET.takeIf { flags.sheet }),
    ),
    ProSection("Ranked", if (flags.ranked) listOf(ProTool.MATCH_LOG, ProTool.SEASONS) else emptyList()),
    ProSection("Learn", listOfNotNull(ProTool.GUIDE, ProTool.DRILLS.takeIf { flags.drills })),
).filter { it.tools.isNotEmpty() }

/** What the tool's icon stands for: each tool has its own, and only the damage calc shares its tab's (it is the Calc tab). */
val ProTool.meaning: IconMeaning get() = when (this) {
    ProTool.CALC -> IconMeaning.Calc
    ProTool.SPEED -> IconMeaning.StatTiers
    ProTool.TYPE_CHART -> IconMeaning.TypeChart
    ProTool.COUNTERS -> IconMeaning.Counters
    ProTool.BUILD -> IconMeaning.BestSix
    ProTool.MY_POKEMON -> IconMeaning.Collection
    ProTool.MATCHUP -> IconMeaning.Matchup
    ProTool.RULES -> IconMeaning.Rules
    ProTool.TRACKER -> IconMeaning.Tracker
    ProTool.BOARD -> IconMeaning.Board
    ProTool.OPTIMIZER -> IconMeaning.Optimizer
    ProTool.MASS_CALC -> IconMeaning.VsMeta
    ProTool.KO_ODDS -> IconMeaning.KoOdds
    ProTool.TEAM_SHEET -> IconMeaning.TeamSheet
    ProTool.MATCH_LOG -> IconMeaning.MatchLog
    ProTool.SEASONS -> IconMeaning.Seasons
    ProTool.DRILLS -> IconMeaning.Train
    ProTool.GUIDE -> IconMeaning.Suggestions
}

/** All tools, route PRO. [onOpen] gets a route (a tab route such as Teams is the shell's to switch to). */
@Composable
fun ProHubScreen(data: GameData, onOpen: (String) -> Unit) {
    val container = LocalAppContainer.current
    val teams by remember(container) { container.teams.teams }.collectAsStateWithLifecycle(null)
    ProHubContent(proHubSections(), teams?.teams.orEmpty(), onOpen, data = data)
}

@Composable
fun ProHubContent(sections: List<ProSection>, teams: List<Team>, onOpen: (String) -> Unit, modifier: Modifier = Modifier, data: GameData? = null) {
    var pickTeam by rememberSaveable { mutableStateOf(false) }
    val open = { tool: ProTool -> tool.route?.let(onOpen) ?: run { pickTeam = true } }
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
    if (pickTeam) {
        PickerDialog(title = "Team sheet for", onDismissRequest = { pickTeam = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
                if (teams.isEmpty()) {
                    TeamSheetEmptyRow { pickTeam = false; onOpen(Routes.TEAMS) }
                } else teams.forEachIndexed { i, t ->
                    if (i > 0) PixelDivider()
                    TeamSheetRow(t, data) { pickTeam = false; onOpen(Routes.teamSheet(t.id)) }
                }
            }
        }
    }
}

/** What TalkBack reads for a "Team sheet for" row: the team and who is on it. */
internal fun teamSheetRowSpoken(name: String, members: List<String>): String =
    "$name: ${if (members.isEmpty()) "no Pokémon yet" else members.joinToString(", ")}"

/** One team: its name, then its six slots as sprites (a plus tile where a slot is empty; decorative, no semantics of its own). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamSheetRow(team: Team, data: GameData?, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val species = team.slots.map { s -> s.speciesId?.let { data?.speciesById?.get(it) } }
    val names = team.slots.mapNotNull { s -> s.speciesId?.let { id -> data?.speciesById?.get(id)?.name ?: id } }
    Column(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).pixelClickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = teamSheetRowSpoken(team.name, names) }.padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OneLineText(team.name, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            team.slots.forEachIndexed { i, s ->
                val sp = species[i]
                if (s.speciesId == null) {
                    Box(Modifier.size(Sprites.inline).background(c.background, PixelShapes.c4).pixelBorder(color = c.outlineVariant, shape = PixelShapes.c4), contentAlignment = Alignment.Center) {
                        PixelIcon(PixelIcons.plus, null, tint = c.onSurfaceVariant)
                    }
                } else Box(Modifier.background(c.surfaceContainerHigh, PixelShapes.c2)) {
                    SpriteSlot(sp?.spriteId ?: s.speciesId, sp?.types?.firstOrNull() ?: "normal", Sprites.inline, shiny = s.shiny, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun TeamSheetEmptyRow(onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).pixelClickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {}.padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(PixelIcons.plus, null, tint = c.onSurface)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Make a team first", style = MaterialTheme.pokiType.cardTitle)
            Text("Team sheets print a saved team.", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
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

private val allOn = ProFlags(tracker = true, prep = true, sheet = true, ranked = true, drills = true)

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1400) @Composable private fun ProHubLight() =
    PokiHelpTheme(darkTheme = false) { Surface { ProHubContent(proHubSections(allOn), emptyList(), {}) } }
@Preview(showBackground = true, widthDp = 360, heightDp = 1200) @Composable private fun ProHubCompact() =
    PokiHelpTheme(darkTheme = false) { Surface { ProHubContent(proHubSections(allOn), emptyList(), {}) } }
@Preview(showBackground = true, widthDp = 411, backgroundColor = 0xFF121430, heightDp = 1200) @Composable private fun ProHubDark() =
    PokiHelpTheme(darkTheme = true) { Surface { ProHubContent(proHubSections(allOn), emptyList(), {}) } }
