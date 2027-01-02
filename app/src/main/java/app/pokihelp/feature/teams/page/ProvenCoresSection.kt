package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonPopUpBody
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Core
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.TeamStyle
import app.pokihelp.core.domain.brain.coreTeam
import app.pokihelp.core.domain.brain.provenCores
import app.pokihelp.core.domain.builder.FunTech
import app.pokihelp.core.domain.builder.funTechs
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.battle.topTournamentTeams
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.teams.brainui.EngineApply
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** The empty team's fourth way to start, and the dialog's title (coach item 5). */
internal const val EMPTY_TEAM_CORE = "Proven cores and fun techs"
internal const val CORES_TITLE = "Cores and techs"
internal const val CORES_TAB = "Proven"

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

/** Whether there is a core to start from: real results with enough teams for one style. Without them no way in is offered. */
fun coresOffered(file: TournamentFile?, data: GameData): Boolean = topTournamentTeams(file, data, n = STYLE_MIN_TEAMS).size >= STYLE_MIN_TEAMS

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
 * new team's slots (the core with its most used sets, the rest empty for Autofill or Fit team). Beside them the fun techs (0.80.0);
 * a team around one starts being built, and [onTech] opens its page. [cores]: real tournament teams are there; without them only the techs show.
 */
@Composable
internal fun ProvenCoresDialog(data: GameData, onDismiss: () -> Unit, cores: Boolean = true, onTech: (main: String) -> Unit = {}, onPick: (List<TeamSlot>) -> Unit) {
    val container = LocalAppContainer.current
    val file by container.meta.tournaments.collectAsStateWithLifecycle()
    val brain by remember(container, data) { container.brainHub.brains(data) }.collectAsStateWithLifecycle(null)
    val found by produceState<Pair<List<StyleCores>, String?>?>(null, file, data) {
        value = withContext(Dispatchers.Default) { runCatching { styleCores(file, data) to coresSource(file, data) }.getOrDefault(emptyList<StyleCores>() to null) }
    }
    // A core with a Pokémon the user blocked is not a suggestion they want.
    val shown = remember(found, brain) { found?.first?.let { all -> coresAllowed(all, (brain as? DefaultTeamBrain)?.bans?.pokemon.orEmpty()) } }
    var techsShown by rememberSaveable { mutableStateOf(!cores) }
    val techs by produceState<List<FunTech>?>(null, brain, techsShown) {
        val b = brain as? DefaultTeamBrain ?: return@produceState
        if (techsShown) value = withContext(Dispatchers.Default) { runCatching { techsOf(b) { ensureActive() } }.getOrElse { if (it is CancellationException) throw it else emptyList() } }
    }
    PickerDialog(if (cores) CORES_TITLE else TECHS_TITLE, onDismiss) {
        if (cores) CoresSwitch(techsShown) { techsShown = it }
        if (techsShown) TechsScroll(techs, data, brain is DefaultTeamBrain, onDismiss, onPick = { buildTech(container, data, it); onTech(techMain(it, data)) })
        else ProvenCoresBody(shown, found?.second, data, enabled = brain is DefaultTeamBrain, onClose = onDismiss) { core ->
            (brain as? DefaultTeamBrain)?.let { onPick(coreTeam(it, core)) }
        }
    }
}

/** Kept for the brain they were worked out with: opening the page again shows them at once. */
private var techsKept: Pair<java.lang.ref.WeakReference<DefaultTeamBrain>, List<FunTech>>? = null
private fun techsOf(b: DefaultTeamBrain, cancel: () -> Unit): List<FunTech> =
    techsKept?.takeIf { it.first.get() === b }?.second ?: funTechs(b, cancel).also { techsKept = java.lang.ref.WeakReference(b) to it }

@Composable
internal fun CoresSwitch(techs: Boolean, onTechs: (Boolean) -> Unit) =
    SegmentedControl(listOf(CORES_TAB, TECHS_TITLE), if (techs) 1 else 0, { onTechs(it == 1) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = Spacing.sm))

@Composable
internal fun ColumnScope.TechsScroll(all: List<FunTech>?, data: GameData, enabled: Boolean = true, onClose: () -> Unit = {}, startOpen: String? = null, onPick: (FunTech) -> Unit) =
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp)) { FunTechsBody(all, data, enabled, onClose, startOpen, onPick) }

/**
 * The dialog's content without the app, for screenshots: one line of styles (one choice; "+N ▾" for the rest), then the chosen style's
 * cores, most teams first. A tap on a core opens it in place with the one gold button. Under them the [source].
 */
@Composable
internal fun ColumnScope.ProvenCoresBody(all: List<StyleCores>?, source: String?, data: GameData, enabled: Boolean = true, onClose: () -> Unit = {}, onPick: (Core) -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
        when {
            all == null -> SkeletonPopUpBody(onClose)
            all.isEmpty() -> Text("No tournament teams yet: cores need real results.", style = t.body, color = muted)
            else -> {
                val current = all.firstOrNull { it.style.name == picked } ?: all.first()
                CompactFilterRow(
                    null, all.map { s -> FilterOption(s.style.label, s === current, { picked = s.style.name; open = null }, spoken = "${s.style.label}, ${s.teams} teams") },
                    single = true, title = "Style",
                )
                current.cores.forEach { c ->
                    val key = c.ids.joinToString()
                    CoreRow(c, data, open == key, enabled, { open = if (open == key) null else key }) { onPick(c) }
                }
            }
        }
        source?.let { Text(it, Modifier.padding(top = Spacing.sm), style = t.caption, color = muted) }
    }
}

/** One core: its Pokémon, how many top teams play it, and with [open] the button that starts a team from it, on a tone of its own. */
@Composable
private fun CoreRow(core: Core, data: GameData, open: Boolean, enabled: Boolean, onOpen: () -> Unit, onPick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val shown = core.ids.map { core.megaForms[it] ?: it }
    val names = shown.joinToString(", ") { displayName(data, it) }
    val sprites: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { shown.forEach { id -> data.speciesById[id]?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.inline, contentDescription = null) } } }
    }
    val large = isLargeText()
    Column(if (open) Modifier.fillMaxWidth().drawBehind { val over = 8.dp.toPx(); drawRect(c.surfaceContainer, Offset(-over, 0f), Size(size.width + 2 * over, size.height)) } else Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
                .pixelClickable(role = Role.Button, onClickLabel = if (open) "Close" else "Open", onClick = onOpen).padding(top = 8.dp, bottom = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(names, style = t.cardTitle)
                Text("Counted in ${core.count} top teams", style = t.caption, color = c.onSurfaceVariant)
                if (large) sprites()
            }
            if (!large) sprites()
        }
        if (open) EngineApply(onPick, Modifier.padding(bottom = 10.dp), label = "Start a team from this core", blocked = "Getting the sets ready".takeUnless { enabled })
        PixelDivider()
    }
}
