package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_FOE_COUNTS
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.liveSpreadPaired
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionRow
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.components.keepParensTogether
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.IncomingSheet
import app.pokihelp.feature.teams.IncomingState
import app.pokihelp.feature.teams.IncomingTeamViewModel
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.feature.teams.usageMon
import kotlinx.coroutines.flow.filterNotNull

/** Who the team can be checked against, besides the top list, and how to choose. Every default does nothing, for previews. */
class FoeChoices(
    val saved: List<Team> = emptyList(), // the player's other teams
    val onFoes: (Foes.Team?) -> Unit = {}, // null: the top list
    val onPaste: () -> Unit = {},
    val onScan: () -> Unit = {},
    val count: Int = TEAM_FOE_COUNT_DEFAULT, // how many top Pokémon, one of TEAM_FOE_COUNTS
    val onCount: (Int) -> Unit = {}, // a new size; it also switches to the top list
)

/** The top list's sizes as the Check against sheet shows them, after a "Top" label: "10" to "50". */
internal fun foeCountLabels(): List<String> = TEAM_FOE_COUNTS.map { "$it" }

/** The size segment shown selected for [count]: its own, else the default's. */
internal fun foeCountIndex(count: Int): Int = TEAM_FOE_COUNTS.indexOf(count).takeIf { it >= 0 } ?: TEAM_FOE_COUNTS.indexOf(TEAM_FOE_COUNT_DEFAULT)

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

/** The chip's words: "vs Top 20", "vs Rain Balance". */
internal fun foesChipText(foes: Foes): String = "vs ${foesShort(foes)}"

/**
 * The small "vs Top 20 ▾" button of Summary, Threats and Damage: it opens the Check against sheet (the top list, or a tournament,
 * saved, pasted or scanned team). [short]: without "vs", for large text and beside a label. The source line that goes with it is the
 * tab's footer ([FoesSource]).
 */
@Composable
internal fun FoesChip(data: GameData, foes: Foes, tournament: List<MetaTeam>, choices: FoeChoices, modifier: Modifier = Modifier, short: Boolean = false) {
    var open by rememberSaveable { mutableStateOf(false) }
    val words = keepParensTogether(foesShort(foes))
    PixelButton(
        if (short) words else "vs $words", { open = true }, modifier.widthIn(max = 200.dp), PixelButtonStyle.Secondary, maxLines = 1,
        spokenText = "Against ${foesShort(foes)}, change", size = PixelButtonSize.Compact, pad = if (short) 10.dp else 8.dp, opensList = true,
    )
    FoesSheets(data, foes, tournament, choices, open) { open = false }
}

/**
 * The Check against sheets while [open] (then the tournament or saved teams it leads to). Damage opens them from its foe picker (B23);
 * [onClose] runs when the last one closes.
 */
@Composable
internal fun FoesSheets(data: GameData, foes: Foes, tournament: List<MetaTeam>, choices: FoeChoices, open: Boolean, onClose: () -> Unit) {
    var next by rememberSaveable { mutableStateOf<FoeSheet?>(null) }
    val sheet = next ?: FoeSheet.SOURCE.takeIf { open }
    val sample = LocalMetaSource.current.isSample
    val teams: (List<Pair<String, List<TeamSlot>>>) -> List<SheetAction> = { list ->
        list.map { (name, slots) ->
            val label = teamLabel(name)
            choiceAction(label, (foes as? Foes.Team)?.let { it.name == label && it.slots == slots } == true, detail = teamNames(data, slots)) { choices.onFoes(Foes.Team(label, slots)) }
        }
    }
    // Live ladder foes carry the credit their API rules ask for, in full and linked (see foesSource): each tab gives it as its footer.
    val close = { next = null; onClose() }
    when (sheet) {
        FoeSheet.SOURCE -> PixelBottomSheet(close, title = "Check against") {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
                SectionLabel("Top Pokémon")
                SegmentedControl(
                    foeCountLabels(), if (foes is Foes.Top) foeCountIndex(choices.count) else -1, { i -> choices.onCount(TEAM_FOE_COUNTS[i]); close() }, Modifier.fillMaxWidth(),
                    contentDescriptions = TEAM_FOE_COUNTS.map { "Top $it" },
                )
                Spacer(Modifier.height(Spacing.sm))
                fun list(label: String, meaning: IconMeaning?, icon: ImageVector, act: () -> Unit) =
                    if (meaning != null) SheetAction(label, meaning, null, opensList = true, onClick = act) else SheetAction(label, icon, null, null, opensList = true, onClick = act)
                val rows = listOfNotNull(
                    (if (sample) list("A sample team", null, PixelIcons.starFilled) { next = FoeSheet.TOURNAMENT } else list("A tournament team", IconMeaning.BestSix, PixelIcons.trophy) { next = FoeSheet.TOURNAMENT })
                        .takeIf { tournament.isNotEmpty() },
                    list("One of my teams", null, Glyphs.person.icon) { next = FoeSheet.SAVED }.takeIf { choices.saved.isNotEmpty() },
                    list("Paste a team", null, Glyphs.copy.icon) { close(); choices.onPaste() },
                    list("Scan a team", null, Glyphs.qr.icon) { close(); choices.onScan() },
                )
                rows.forEachIndexed { i, a -> if (i > 0) PixelDivider(); ActionRow(a, onClick = a.onClick) }
            }
        }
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
    }, vm::retry, vm::dismiss, { vm.handle(it, latest) })
}
