package app.pokihelp.feature.replay

import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.MascotScreen
import app.pokihelp.core.designsystem.mascot.MascotSpot
import app.pokihelp.core.designsystem.mascot.rememberMascotState
import androidx.compose.foundation.layout.padding
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelTabRow
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.replay.KeyMoment
import app.pokihelp.core.domain.replay.ReplayReview
import app.pokihelp.core.domain.replay.TheirSet
import app.pokihelp.core.domain.replay.turnLabel
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.ranked.RANKED_READY
import app.pokihelp.feature.teams.PixelTextBox
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/** Gates replay review (P7), the Showdown name setting and replay links shared into the app. */
const val REPLAY_READY = true

private val TABS = listOf("Key moments", "Turns", "Their sets", "Speed")
private val HELP = HelpTopic(
    "Replay review",
    listOf(
        "Paste a replay.pokemonshowdown.com link and tap Read. The app fetches only that replay.",
        "Pick which side you were. Your Showdown name in Settings picks it for you.",
        "Their sets: what the replay showed, plus a guess at the rest from usage stats.",
        "Speed: who moved first when both used moves of the same priority, outside Trick Room.",
    ),
    "\"Floette-Mega moved before Basculegion\" means that Floette was faster on that turn.",
)

/** P7, route REPLAY (spec 8.7); [link] is the pasted or shared link, if any: it is read at once. */
@Composable
fun ReplayScreen(data: GameData, link: String?, onOpenMatch: (String) -> Unit, onOpenPokemon: (String) -> Unit) {
    val container = LocalAppContainer.current
    val vm: ReplayViewModel = viewModel(
        key = "replay-${link?.take(300)}-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                ReplayViewModel(
                    data, { fetchReplay(container.http, it) }, { d -> container.meta.bestUsage(d, data) },
                    { container.preferences.showdownName.first() },
                    container.matches::update, { UUID.randomUUID().toString() }, unreadable = { container.matches.state.first().unreadable },
                    // Live sets for the replay's own Pokémon too, when live ranks are shown. In the app's scope, so leaving at once
                    // does not drop a half-done load; the review shows meanwhile and refines when this returns.
                    loadSets = { d, ids -> container.appScope.launch { loadReplaySets(container.meta, data, d, ids) }.join() },
                ).also { m -> link?.let { m.read(it.take(300)) } }
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val teams by remember { container.teams.teams.map { it.teams } }.collectAsStateWithLifecycle(emptyList())
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.messages.collect { m ->
            if (m.openNow && m.openId != null) { onOpenMatch(m.openId); return@collect } // saved: straight to the editor to add a note
            val r = snackbar.showSnackbar(m.text, actionLabel = if (m.openId != null) "Open" else null, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) m.openId?.let(onOpenMatch)
        }
    }
    var text by rememberSaveable { mutableStateOf(link.orEmpty().take(300)) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val capped = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()
    HelpInTopBar(HELP) // here, not in the input card: that is a lazy item and would drop the "?" when scrolled off
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Rhythm.block, bottom = Spacing.xl * 3),
            verticalArrangement = Arrangement.spacedBy(Rhythm.item),
        ) {
            item(key = "input") { InputCard(text, { text = it }, { vm.read(text) }, state !is ReplayState.Loading, capped) }
            when (val s = state) {
                ReplayState.Idle -> item(key = "idle") {
                    Box(capped.padding(top = 40.dp), contentAlignment = Alignment.Center) {
                        MascotSpot(MascotCue(BittoPose.Thinking, null), rememberMascotState(MascotScreen.EMPTY))
                    }
                }
                ReplayState.Loading -> item(key = "loading") {
                    Column(capped, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        SkeletonBlock(Modifier.fillMaxWidth().height(96.dp)); SkeletonBlock(Modifier.fillMaxWidth().height(200.dp))
                    }
                }
                is ReplayState.Problem -> item(key = "problem") {
                    PixelCard(capped, contentGap = Spacing.sm) {
                        StatusBadge("Problem", PixelIcons.warn, StatusTone.BAD)
                        Body(s.message)
                        if (s.retry) PixelButton("Try again", vm::retry, style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh)
                    }
                }
                is ReplayState.Ready -> {
                    item(key = "header") { Header(s.review, capped) }
                    item(key = "side") { SideCard(s.review, s.team, teams, vm::pickSide, vm::linkTeam, capped) }
                    item(key = "tabs") { PixelTabRow(TABS, tab, { tab = it }, capped, scrollable = true) }
                    tabItems(tab, s, data, onOpenPokemon, capped)
                    if (RANKED_READY) item(key = "save") {
                        PixelButton("Save match", vm::saveToLog, capped, icon = PixelIcons.download, enabled = s.review.mySide != null,
                            shorter = listOf("Save"), spokenText = "Save this replay to your match log")
                    }
                }
            }
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InputCard(text: String, onText: (String) -> Unit, onRead: () -> Unit, enabled: Boolean, modifier: Modifier) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    PixelCard(modifier) {
        Text("Showdown replay link", Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            PixelTextBox(text, { onText(it.take(300)) }, "Showdown replay link", "Paste a replay link", Modifier.weight(1f))
            PixelButton("Paste", {
                scope.launch {
                    val clip = clipboard.getClipEntry()?.clipData
                    // coerceToText can read a content URI: off the main thread.
                    val t = withContext(Dispatchers.IO) { clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty() }
                    if (t.isNotBlank()) onText(t.trim().take(300))
                }
            }, style = PixelButtonStyle.Secondary, spokenText = "Paste a link")
        }
        PixelButton(
            "Read", onRead, Modifier.fillMaxWidth(), enabled = enabled && text.isNotBlank(), spokenText = "Read the replay",
            disabledReason = readBlockedReason(text, !enabled),
        )
    }
}

@Composable
private fun Header(r: ReplayReview, modifier: Modifier) = PixelCard(modifier, kind = CardKind.Hero, band = MaterialTheme.colorScheme.outlineVariant) {
    Text(r.format, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
    Body(listOfNotNull(r.rating?.let { "Rating $it" }, dateText(r.uploadedAt), if (r.doubles) "Doubles" else "Singles").joinToString(" · "))
    Body("Side 1: ${r.players[0]}")
    Body("Side 2: ${r.players[1]}")
    if (r.notChampions) StatusBadge("This isn't a Champions battle. Sets and calcs may not match.", PixelIcons.warn, StatusTone.WARN)
    if (r.openSheets) StatusBadge("Open team sheets", PixelIcons.info, StatusTone.NEUTRAL)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SideCard(r: ReplayReview, team: Team?, teams: List<Team>, onSide: (Int?) -> Unit, onTeam: (Team?) -> Unit, modifier: Modifier) = PixelCard(modifier) {
    Text("You were:", style = MaterialTheme.pokiType.cardTitle)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        LabelGroup(r.players.mapIndexed { i, p -> sideChipLabel(i, p) }) {
            r.players.forEachIndexed { i, p ->
                PixelFilterChip(sideChipLabel(i, p), r.mySide == i, { onSide(if (r.mySide == i) null else i) })
            }
        }
    }
    if (r.mySide == null) Body("Pick your side to see their sets and save the match.")
    if (r.mySide != null && teams.isNotEmpty()) {
        Text("Link my team (optional)", style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold)
        TeamPickerRow(teams, team?.id, { id -> onTeam(if (id == team?.id) null else teams.firstOrNull { it.id == id }) })
        Body("A linked team adds speed reads against your own builds to their sets.")
    }
}

/** One lazy row of a tab. Keys use list positions: names can repeat (two unknown Pokémon, the same species on both sides). */
internal sealed interface ReplayRow {
    val key: String
    data class Moment(override val key: String, val moment: KeyMoment) : ReplayRow
    data class TurnHead(override val key: String, val turn: Int) : ReplayRow
    data class Line(override val key: String, val text: String) : ReplayRow
    data class Set(override val key: String, val set: TheirSet) : ReplayRow
}

/** The rows of [tab] (0 Key moments, 1 Turns, 2 Their sets, 3 Speed), one per moment, turn heading, event, set or fact. */
internal fun replayRows(s: ReplayState.Ready, tab: Int): List<ReplayRow> {
    val r = s.review
    return when (tab) {
        0 -> r.moments.mapIndexed { i, m -> ReplayRow.Moment("m-$i", m) }
        1 -> r.turns.flatMapIndexed { t, events ->
            if (events.isEmpty()) emptyList() else listOf(ReplayRow.TurnHead("t-$t", t)) + events.mapIndexed { j, e -> ReplayRow.Line("e-$t-$j", e.text) }
        }
        2 -> s.sets.mapIndexed { i, set -> ReplayRow.Set("set-$i", set) }
        else -> r.speedFacts.mapIndexed { i, f ->
            ReplayRow.Line("f-$i", "${turnLabel(f.turn)}: ${f.faster} moved before ${f.slower}" + if (f.conditions.isNotEmpty()) " · ${f.conditions}" else "")
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.tabItems(tab: Int, s: ReplayState.Ready, data: GameData, onOpenPokemon: (String) -> Unit, capped: Modifier) {
    val r = s.review
    val rows = replayRows(s, tab)
    item(key = "note-$tab") {
        when {
            tab == 0 && rows.isEmpty() -> Body("No key moments in this replay.", capped)
            tab == 2 && r.mySide == null -> Body("Pick your side above to see their sets.", capped)
            tab == 2 -> Column(capped, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                HonestyNote("\"Likely\" lines are guesses from usage stats and what this replay showed.")
                s.usage?.let { BestSourceLine(it) }
            }
            tab == 3 -> Column(capped, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                HonestyNote("Only moves of the same priority, outside Trick Room, before any Speed change that turn.")
                if (rows.isEmpty()) Body("No clear speed reads in this replay.")
            }
        }
    }
    items(rows, key = { it.key }) { row ->
        when (row) {
            is ReplayRow.Moment -> ReasonLine(Reason(row.key, row.moment.text, tone = row.moment.tone), capped)
            is ReplayRow.TurnHead -> Text(turnLabel(row.turn), capped.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
            is ReplayRow.Line -> Body(row.text, capped)
            is ReplayRow.Set -> TheirSetCard(row.set, data, onOpenPokemon, capped)
        }
    }
}

@Composable
private fun TheirSetCard(set: TheirSet, data: GameData, onOpenPokemon: (String) -> Unit, modifier: Modifier) = PixelCard(modifier) {
    val m = set.mon
    val id = m.speciesId
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).let { if (id != null) it.clickable(role = Role.Button, onClickLabel = "Open ${m.name}") { onOpenPokemon(id) } else it },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(breakAfterHyphen(m.name), Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
        when {
            !m.brought -> StatusBadge("Not brought", PixelIcons.info, StatusTone.NEUTRAL)
            m.fromSheet -> StatusBadge("From open team sheet", PixelIcons.check, StatusTone.GOOD)
        }
    }
    if (!m.brought) return@PixelCard
    val seen = listOfNotNull(
        m.megaForm?.let { "Mega: ${displayName(data, it)}" },
        m.item?.let { "Item: ${data.itemsById[it]?.name ?: it}" + if (m.itemGone) " (gone)" else "" },
        m.ability?.let { "Ability: ${data.abilitiesById[it]?.name ?: it}" },
        m.moves.takeIf { it.isNotEmpty() }?.joinToString(", ", "Moves: ") { data.movesById[it]?.name ?: it },
    )
    Text("Seen", style = MaterialTheme.pokiType.eyebrow, fontWeight = FontWeight.SemiBold)
    if (seen.isEmpty()) Body("Nothing revealed.") else seen.forEach { Body(it) }
    if (set.rest.isNotEmpty()) {
        Text("Likely rest", style = MaterialTheme.pokiType.eyebrow, fontWeight = FontWeight.SemiBold)
        set.rest.forEach { Body(it) }
    }
}

/** The live sets a replay's guesses read: the top 20, then its own Pokémon. A failure only leaves the guesses as they are. */
private suspend fun loadReplaySets(meta: app.pokihelp.core.data.meta.MetaRepository, data: GameData, doubles: Boolean, ids: List<String>) {
    try {
        meta.loadLiveSets(doubles, data)
        meta.loadLiveSetsOf(doubles, ids)
    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { }
}

/** Why Read is off: only a blank field says so (not while a read runs). */
internal fun readBlockedReason(text: String, loading: Boolean): String? = if (!loading && text.isBlank()) "Paste a link first" else null

/** "Side 1 · Alice": the chip says (and TalkBack reads) the side too, so similar or long names stay clear. */
internal fun sideChipLabel(side: Int, name: String) = if (name == "Side ${side + 1}") name else "Side ${side + 1} · $name"

@Composable
private fun Body(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

private fun dateText(epochSeconds: Long): String? = epochSeconds.takeIf { it > 0 }?.let {
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()).format(Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault()))
}
