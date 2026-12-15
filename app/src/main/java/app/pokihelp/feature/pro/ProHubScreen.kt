package app.pokihelp.feature.pro

import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.ProIcons
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.drills.DRILLS_READY
import app.pokihelp.feature.export.SHEET_READY
import app.pokihelp.feature.placeholder.ComingSoonScreen
import app.pokihelp.feature.prep.PREP_READY
import app.pokihelp.feature.ranked.RANKED_READY
import app.pokihelp.feature.replay.REPLAY_READY
import app.pokihelp.feature.teams.ActionSheet
import app.pokihelp.feature.teams.SheetAction
import app.pokihelp.feature.tracker.TRACKER_READY
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.Routes

/** The hub's flags in one place, so [proHubSections] can be tested with any mix. */
data class ProFlags(
    val tracker: Boolean = TRACKER_READY, val replay: Boolean = REPLAY_READY, val prep: Boolean = PREP_READY,
    val sheet: Boolean = SHEET_READY, val ranked: Boolean = RANKED_READY, val drills: Boolean = DRILLS_READY,
) {
    val any: Boolean get() = tracker || replay || prep || sheet || ranked || drills
}

/** True once any hub tool is ready: Home shows its "Pro" tile from then on. */
val ANY_PRO_READY: Boolean get() = ProFlags().any

/** One hub row. [route] null: Team sheet, which first asks which team. */
enum class ProTool(val title: String, val line: String, val route: String?) {
    TRACKER("Battle tracker", "Track a live battle and narrow their sets", Routes.tracker()),
    REPLAY("Replay review", "Read a Showdown replay", Routes.replay()),
    OPTIMIZER("Spread optimizer", "Stat Points that meet your goals", Routes.optimizer()),
    MASS_CALC("Vs the meta", "One Pokémon against the top threats", Routes.massCalc()),
    KO_ODDS("KO odds", "KO chances over two turns", Routes.KO_ODDS),
    TEAM_SHEET("Team sheet", "Print your team or a cheat sheet", null),
    MATCH_LOG("Match log", "Log battles and see what works", Routes.matches()),
    SEASONS("Season goals", "Set a rating goal and track it", Routes.SEASONS),
    DRILLS("Pro drills", "Speed, OHKO and lead drills", Routes.drills()),
}

data class ProSection(val title: String, val tools: List<ProTool>)

/** Spec 8.1: Battle, Prep, Ranked, Practice; a row shows only when its flag is true, a section with no rows is hidden. */
fun proHubSections(flags: ProFlags = ProFlags()): List<ProSection> = listOf(
    ProSection("Battle", listOfNotNull(ProTool.TRACKER.takeIf { flags.tracker }, ProTool.REPLAY.takeIf { flags.replay })),
    ProSection(
        "Prep",
        (if (flags.prep) listOf(ProTool.OPTIMIZER, ProTool.MASS_CALC, ProTool.KO_ODDS) else emptyList()) + listOfNotNull(ProTool.TEAM_SHEET.takeIf { flags.sheet }),
    ),
    ProSection("Ranked", if (flags.ranked) listOf(ProTool.MATCH_LOG, ProTool.SEASONS) else emptyList()),
    ProSection("Practice", listOfNotNull(ProTool.DRILLS.takeIf { flags.drills })),
).filter { it.tools.isNotEmpty() }

internal val ProTool.icon: ImageVector get() = when (this) {
    ProTool.TRACKER -> ProIcons.tracker
    ProTool.REPLAY -> ProIcons.replay
    ProTool.OPTIMIZER -> ProIcons.optimize
    ProTool.MASS_CALC -> ProIcons.target
    ProTool.KO_ODDS -> ProIcons.target
    ProTool.TEAM_SHEET -> ProIcons.sheet
    ProTool.MATCH_LOG -> ProIcons.matchLog
    ProTool.SEASONS -> ProIcons.trophy
    ProTool.DRILLS -> ProIcons.drill
}

/** Route PRO. [onOpen] gets a route (a tab route such as Teams is the shell's to switch to). */
@Composable
fun ProHubScreen(data: GameData, onOpen: (String) -> Unit) {
    val container = LocalAppContainer.current
    val teams by remember(container) { container.teams.teams }.collectAsStateWithLifecycle(null)
    ProHubContent(proHubSections(), teams?.teams.orEmpty(), onOpen)
}

@Composable
fun ProHubContent(sections: List<ProSection>, teams: List<Team>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    if (sections.isEmpty()) {
        ComingSoonScreen("Pro tools arrive soon", "Battle, prep, ranked and practice tools for tournament play.", modifier)
        return
    }
    var pickTeam by rememberSaveable { mutableStateOf(false) }
    val pro = LocalProMode.current // Pro mode keeps the hub tighter
    val dense = LocalDenseTokens.current
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.sm, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(if (pro) Spacing.md else Rhythm.section),
    ) {
        sections.forEach { s ->
            Column(verticalArrangement = Arrangement.spacedBy(if (pro) dense.headerGap else 0.dp)) {
                SectionHeader(s.title)
                PixelCard {
                    s.tools.forEach { tool ->
                        ProToolRow(tool.icon, tool.title, tool.line) { tool.route?.let(onOpen) ?: run { pickTeam = true } }
                    }
                }
            }
        }
    }
    if (pickTeam) {
        val actions = teams.map { t -> SheetAction(breakAfterHyphen(t.name), PixelIcons.teams) { onOpen(Routes.teamSheet(t.id)) } }
            .ifEmpty { listOf(SheetAction("Make a team first", PixelIcons.plus, "Team sheets print a saved team.") { onOpen(Routes.TEAMS) }) }
        ActionSheet("Team sheet for", actions) { pickTeam = false }
    }
}

/** A whole-row 48dp button: glyph, title, one line (wraps by words), chevron. Shared with the team editor's Pro tools card. */
@Composable
internal fun ProToolRow(icon: ImageVector, title: String, line: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = LocalDenseTokens.current.rowMin).clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}.padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelImage(icon, 28.dp, null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.pokiType.cardTitle)
            Text(line, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
        }
        PixelIcon(PixelIcons.chevronRight, null, tint = c.onSurfaceVariant)
    }
}

private val allOn = ProFlags(tracker = true, replay = true, prep = true, sheet = true, ranked = true, drills = true)

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 1400) @Composable private fun ProHubLight() =
    PokiHelpTheme(darkTheme = false) { Surface { ProHubContent(proHubSections(allOn), emptyList(), {}) } }
@Preview(showBackground = true, widthDp = 360, heightDp = 1200) @Composable private fun ProHubCompact() =
    PokiHelpTheme(darkTheme = false) { Surface { ProHubContent(proHubSections(allOn), emptyList(), {}) } }
@Preview(showBackground = true, widthDp = 411, backgroundColor = 0xFF121430, heightDp = 1200) @Composable private fun ProHubDark() =
    PokiHelpTheme(darkTheme = true) { Surface { ProHubContent(proHubSections(allOn), emptyList(), {}) } }
