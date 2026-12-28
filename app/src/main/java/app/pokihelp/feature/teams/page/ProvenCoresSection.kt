package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Core
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.TeamStyle
import app.pokihelp.core.domain.brain.coreTeam
import app.pokihelp.core.domain.brain.provenCores
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.battle.topTournamentTeams
import app.pokihelp.feature.meta.dateText
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The empty team's fourth way to start, and the dialog's title (coach item 5). */
internal const val EMPTY_TEAM_CORE = "Start from a proven core"
internal const val CORES_TITLE = "Proven cores"

/** A style needs this many top teams to show in the picker. */
const val STYLE_MIN_TEAMS = 3

/** The cores of each style that has any, read once from the tournament teams. */
data class StyleCores(val style: TeamStyle, val teams: Int, val cores: List<Core>)

/** Every style with at least one core among [file]'s teams, in the styles' order. Empty without real tournament teams. */
fun styleCores(file: TournamentFile?, data: GameData): List<StyleCores> {
    val teams = topTournamentTeams(file, data, n = Int.MAX_VALUE).map { it.team }
    if (teams.isEmpty()) return emptyList()
    // A style shows once at least [STYLE_MIN_TEAMS] top teams play it: fewer is a pick, not a style.
    return TeamStyle.entries.mapNotNull { s ->
        val cores = provenCores(data, teams, s)
        cores.firstOrNull()?.takeIf { it.of >= STYLE_MIN_TEAMS }?.let { StyleCores(s, it.of, cores) }
    }
}

/** [all] without the cores holding a Pokémon of [banned], and without styles left empty. */
internal fun coresAllowed(all: List<StyleCores>, banned: Set<String>): List<StyleCores> =
    if (banned.isEmpty()) all else all.map { s -> s.copy(cores = s.cores.filter { c -> c.ids.none { it in banned } }) }.filter { it.cores.isNotEmpty() }

/** "Counted in 137 top tournament teams · Limitless tournament results · 22 Dec 2026". */
fun coresSource(file: TournamentFile?, data: GameData): String? {
    file ?: return null
    val n = topTournamentTeams(file, data, n = Int.MAX_VALUE).size
    return "Counted in $n top tournament teams · ${file.source} · ${dateText(file.generatedAt.take(10))}"
}

/**
 * The proven-core picker: the tournament teams and a brain from the app, the cores worked out off the main thread. [onPick] gets the
 * new team's slots (the core with its most used sets, the rest empty for Autofill or Fit team).
 */
@Composable
internal fun ProvenCoresDialog(data: GameData, onDismiss: () -> Unit, onPick: (List<TeamSlot>) -> Unit) {
    val container = LocalAppContainer.current
    val file by container.meta.tournaments.collectAsStateWithLifecycle()
    val brain by remember(container, data) { container.brainHub.brains(data) }.collectAsStateWithLifecycle(null)
    val found by produceState<Pair<List<StyleCores>, String?>?>(null, file, data) {
        value = withContext(Dispatchers.Default) { runCatching { styleCores(file, data) to coresSource(file, data) }.getOrDefault(emptyList<StyleCores>() to null) }
    }
    // A core with a Pokémon the user blocked is not a suggestion they want.
    val shown = remember(found, brain) { found?.first?.let { all -> coresAllowed(all, (brain as? DefaultTeamBrain)?.bans?.pokemon.orEmpty()) } }
    PickerDialog(CORES_TITLE, onDismiss) {
        ProvenCoresBody(shown, found?.second, data, enabled = brain is DefaultTeamBrain) { core ->
            (brain as? DefaultTeamBrain)?.let { onPick(coreTeam(it, core)) }
        }
    }
}

/**
 * The dialog's content without the app, for screenshots: one line of styles (one choice; "+N ▾" for the rest), then the chosen style's
 * cores, most teams first, each "Farigiraf + Rillaboom" with "5 of 10 teams" (and its Mega), then what happens next and the [source].
 */
@Composable
internal fun ProvenCoresBody(all: List<StyleCores>?, source: String?, data: GameData, enabled: Boolean = true, onPick: (Core) -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        when {
            all == null -> Text("Counting the tournament teams…", style = t.body, color = muted)
            all.isEmpty() -> Text("No tournament teams yet: cores need real results.", style = t.body, color = muted)
            else -> {
                val current = all.firstOrNull { it.style.name == picked } ?: all.first()
                CompactFilterRow(
                    "Style",
                    all.map { s -> FilterOption(s.style.label, s === current, { picked = s.style.name }, spoken = "${s.style.label}, ${s.teams} teams") },
                    single = true,
                )
                Text("${current.style.label}: ${current.teams} teams", style = t.caption, color = muted)
                current.cores.forEachIndexed { i, c ->
                    if (i > 0) PixelDivider()
                    CoreRow(c, data, enabled) { onPick(c) }
                }
                Text("Its usual sets go in; then Autofill or Fit team fills the rest.", style = t.caption, color = muted)
            }
        }
        source?.let { Text(it, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}

@Composable
private fun CoreRow(core: Core, data: GameData, enabled: Boolean, onClick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val names = core.ids.joinToString(" + ") { id -> displayName(data, core.megaForms[id] ?: id) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(enabled = enabled, role = Role.Button, onClickLabel = "Start a team from this core", onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(names, Modifier.weight(1f), style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${core.count} of ${core.of}", style = t.numberDense, color = muted)
        PixelIcon(PixelIcons.chevronRight, null)
    }
}
