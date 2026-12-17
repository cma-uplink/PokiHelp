package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.ActionSheet
import app.pokihelp.feature.teams.IncomingSheet
import app.pokihelp.feature.teams.IncomingState
import app.pokihelp.feature.teams.IncomingTeamViewModel
import app.pokihelp.core.data.meta.ThreatSettings
import app.pokihelp.core.data.meta.ThreatSource
import app.pokihelp.feature.teams.PickerField
import app.pokihelp.feature.teams.SheetAction
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.choiceAction
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.feature.teams.teamLabel
import kotlinx.coroutines.flow.filterNotNull

/** Who the team can be checked against, besides the top list, and how to choose. Every default does nothing, for previews. */
class FoeChoices(
    val saved: List<Team> = emptyList(), // the player's other teams
    val onFoes: (Foes.Team?) -> Unit = {}, // null: the top list
    val onPaste: () -> Unit = {},
    val onScan: () -> Unit = {},
    val threats: ThreatSettings = ThreatSettings(), // the threat-list setting, changed from the Threats tab
    val onThreatCount: (Int) -> Unit = {},
    val onThreatSource: (ThreatSource) -> Unit = {},
)

/** "Top 20 · Smogon, Nov 2026", "Top 20 · Tournament teams", "Top 20 · Sample", or the team's name. */
internal fun foesLabel(foes: Foes): String = when (foes) {
    is Foes.Top -> "Top ${foes.ids.size} · " + if (foes.sets.isNotEmpty()) "Tournament teams" else (foes.label?.let { l -> l + foes.usage?.let { ", ${monthText(it.month)}" }.orEmpty() } ?: SAMPLE_LABEL)
    is Foes.Team -> foes.name
}

/** A team's Pokémon in words, for a list of teams. */
internal fun teamNames(data: GameData, slots: List<TeamSlot>): String = slots.mapNotNull { battleSpecies(data, it)?.name }.joinToString(", ")

private enum class FoeSheet { SOURCE, TOURNAMENT, SAVED }

/** The one control Threats, Speed and Damage share: the top list, or a tournament, saved, pasted or scanned team. */
@Composable
internal fun FoesControl(data: GameData, foes: Foes, tournament: List<MetaTeam>, choices: FoeChoices) {
    var sheet by rememberSaveable { mutableStateOf<FoeSheet?>(null) }
    val sample = LocalMetaSource.current.isSample
    val teams: (List<Pair<String, List<TeamSlot>>>) -> List<SheetAction> = { list ->
        list.map { (name, slots) ->
            val label = teamLabel(name)
            choiceAction(label, (foes as? Foes.Team)?.let { it.name == label && it.slots == slots } == true, detail = teamNames(data, slots)) { choices.onFoes(Foes.Team(label, slots)) }
        }
    }
    PickerField("Against", foesLabel(foes), { sheet = FoeSheet.SOURCE }, Modifier.fillMaxWidth())
    val close = { sheet = null }
    when (sheet) {
        FoeSheet.SOURCE -> ActionSheet("Check against", listOfNotNull(
            choiceAction("Top Pokémon", foes is Foes.Top, PixelIcons.meta, "The most used in this format") { choices.onFoes(null) },
            SheetAction(if (sample) "A sample team" else "A tournament team", PixelIcons.teams, if (sample) "Examples, not real results" else "Top placings, with their sets") { sheet = FoeSheet.TOURNAMENT }
                .takeIf { tournament.isNotEmpty() },
            SheetAction("One of my teams", PixelIcons.teams) { sheet = FoeSheet.SAVED }.takeIf { choices.saved.isNotEmpty() },
            SheetAction("Paste a team", PixelIcons.copy, "Showdown text or a pokepast.es link you copied", choices.onPaste),
            SheetAction("Scan a team", ShareIcons.qr, "A QR code from a friend's phone", choices.onScan),
        ), close)
        FoeSheet.TOURNAMENT -> ActionSheet(if (sample) "Sample teams" else "Tournament teams", teams(tournament.map { it.name to it.slots }), close)
        FoeSheet.SAVED -> ActionSheet("My teams", teams(choices.saved.map { it.name to it.slots }), close)
        null -> {}
    }
}

/** A pasted or scanned team through the app's importer: the same preview, but it is only checked against, not saved. */
@Composable
internal fun FoeImport(vm: IncomingTeamViewModel, data: GameData, onFoes: (Foes.Team) -> Unit) {
    val latest by rememberUpdatedState(data)
    LaunchedEffect(vm) { vm.scanned.filterNotNull().collect { vm.scanned.value = null; vm.handle(it, latest) } }
    val state by vm.state.collectAsStateWithLifecycle()
    IncomingSheet(state, "Check against this team?", "Check against it", {
        (state as? IncomingState.Preview)?.result?.let { onFoes(Foes.Team(it.name?.let(::teamLabel) ?: "Pasted team", it.slots)) }
        vm.dismiss()
    }, vm::retry, vm::dismiss)
}
