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
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.liveSpreadPaired
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.pro.monthText
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.feature.teams.IncomingSheet
import app.pokihelp.feature.teams.IncomingState
import app.pokihelp.feature.teams.IncomingTeamViewModel
import app.pokihelp.feature.teams.PickerField
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.feature.teams.usageMon
import kotlinx.coroutines.flow.filterNotNull

/** Who the team can be checked against, besides the top list, and how to choose. Every default does nothing, for previews. */
class FoeChoices(
    val saved: List<Team> = emptyList(), // the player's other teams
    val onFoes: (Foes.Team?) -> Unit = {}, // null: the top list
    val onPaste: () -> Unit = {},
    val onScan: () -> Unit = {},
)

/** "Top 20 · Pokémon Champions Battle Data, updated 22 Dec 2026", "Top 20 · Smogon, Nov 2026", "Top 20 · Sample", or the team's name. */
internal fun foesLabel(foes: Foes): String = when (foes) {
    is Foes.Top -> "Top ${foes.ids.size} · " + when {
        foes.updated != null -> "$BATTLE_DATA_NAME, updated ${dateText(foes.updated)}"
        else -> foes.label?.let { l -> l + foes.usage?.let { ", ${monthText(it.month)}" }.orEmpty() } ?: SAMPLE_LABEL
    }
    is Foes.Team -> foes.name
}

/** Where a top foe's set comes from, under its Damage card: the ladder's most common choices, or the Smogon file's most used set. */
internal fun topSetNote(top: Foes.Top): String =
    if (top.updated != null) LIVE_SET_NOTE else "Most used set: " + (top.label?.let { "$it, ${monthText(top.usage!!.month)}" } ?: SAMPLE_LABEL)

/**
 * A live threat's set: the most common moves, item and ability, with the most common nature and SP spread paired as a guess
 * (the API lists those two apart).
 */
const val LIVE_SET_NOTE = "Most common choices on the ladder"

/** A live threat whose ladder rows had no nature or no SP spread, so [liveSetMon] took a Smogon or default spread. */
const val LIVE_GUESS_NOTE = "Most common moves, item and ability on the ladder, with a typical nature and SP"

/** [id]'s set note in the top list [top]: the ladder's choices, saying so when its nature and SP are a typical build. */
internal fun topSetNote(data: GameData, top: Foes.Top, id: String): String =
    if (top.updated != null && spreadGuessed(data, top, id)) LIVE_GUESS_NOTE else topSetNote(top)

/** True when live foe [id]'s nature and SP did not come from the ladder's rows (see [liveSpreadPaired]). */
private fun spreadGuessed(data: GameData, top: Foes.Top, id: String): Boolean = usageMon(top.usage, id)?.let { !liveSpreadPaired(it, data) } == true

/** What the Speed tab says the top foes run; it names a typical nature and SP when any live foe needed one. */
internal fun speedFoesNote(data: GameData, foes: Foes): String = when {
    foes !is Foes.Top -> ""
    foes.updated == null -> " Foes use their most used set."
    foes.ids.any { spreadGuessed(data, foes, it) } -> " Foes use the most common choices on the ladder; some have a typical nature and SP instead."
    else -> " Foes use the most common choices on the ladder."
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
    // Live ladder foes carry the credit their API rules ask for, in full and linked.
    (foes as? Foes.Top)?.updated?.let { SourceLine(BATTLE_DATA_NAME, sourceLabel(live = true, updated = dateText(it)), BATTLE_DATA_SITE) }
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
