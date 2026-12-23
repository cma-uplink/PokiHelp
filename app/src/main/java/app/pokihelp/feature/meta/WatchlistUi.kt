package app.pokihelp.feature.meta

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.PercentText
import app.pokihelp.feature.pro.TrendWord
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.ActionRow
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.ui.LocalAppContainer

const val WATCH_NOTE = "Rising and popular Pokémon your team has one answer or none to."
const val WATCH_EMPTY = "Your team has 2 or more answers to every rising threat."
const val WATCH_RULE = "An answer wins the duel against the threat's most used set: it KOs in fewer turns, or in as many and moves first. " +
    "A move that charges takes two turns. " +
    "A speed tie counts half."

/** Spec 8.2 Watchlist: team picker, the honesty note, one card per threat with its answers and a Fixes sheet. */
@Composable
internal fun WatchlistTab(
    vm: MetaViewModel, s: MetaState, data: GameData, list: LazyListState, checking: Boolean, writing: Boolean,
    onOpenPokemon: (String) -> Unit, onOpenTeam: (String) -> Unit, onOpenCounters: (threat: String, team: String) -> Unit,
) {
    val watch by vm.watch.collectAsStateWithLifecycle()
    val teams by vm.teamList.collectAsStateWithLifecycle()
    val fixes by vm.fixes.collectAsStateWithLifecycle()
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    val container = LocalAppContainer.current
    // The tab was opened: live sets for the top list and for the ladder's risers, which may sit outside it.
    val risers = remember(s.liveMovers) { s.liveMovers?.sections?.let { it.rising + it.new }?.map { it.id }.orEmpty() }
    LaunchedEffect(container, data, s.doubles, risers) { loadWhenRanked(container.meta, container.appScope, data, s.doubles, TOP_THREATS, risers) }
    val liveDay = (watch as? WatchUi.Ready)?.best?.updated
    MetaList(list) {
        item(key = "header") { liveDay?.let { LiveRanksHeader(it, s.doubles, checking, vm::onCheck, notes = listOf(WATCH_RULE)) } ?: UsageHeader(s, checking, vm::onCheck, notes = listOf(WATCH_RULE)) }
        when (val w = watch) {
            WatchUi.Loading -> item { SkeletonBlock(Capped.height(160.dp)) }
            WatchUi.NoTeams -> item {
                EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team to see its watchlist.", Capped) {
                    PixelButton("New team", { vm.onNewTeam(onOpenTeam) }, icon = PixelIcons.plus, enabled = !writing, spokenText = "Make a team")
                }
            }
            WatchUi.NoUsage -> item { EmptyState(BittoPose.Error, LOAD_TITLE, LOAD_BODY, Capped) }
            is WatchUi.Problem -> item { EmptyState(BittoPose.Error, w.title, w.body, Capped) }
            is WatchUi.Ready -> {
                item(key = "teams") { TeamPickerRow(teams, w.team.id, vm::onTeam, Capped) }
                item(key = "note") { HonestyNote(WATCH_NOTE, Capped) }
                val filled = w.team.slots.any { it.speciesId != null }
                when {
                    !filled -> item(key = "empty") { Body("Add Pokémon to ${w.team.name.ifBlank { "this team" }} to see its watchlist.", Capped) }
                    w.rows.isEmpty() -> item(key = "clear") { EmptyState(BittoPose.Happy, "No gaps found", WATCH_EMPTY, Capped) }
                    else -> {
                        items(w.rows.chunked(perRow), key = { row -> "w-" + row.first().candidate.id }) { row ->
                            Row(Capped, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                row.forEach { r ->
                                    // Live rows take their trend from live history only, never from the Smogon file.
                                    val trend = if (liveDay != null) w.trends.firstOrNull { it.mon.id == r.candidate.id } else s.format?.let { trendOf(it, r.candidate.threat.mon) }
                                    WatchCard(r, data, trend, r.candidate.id in w.newIds, { onOpenPokemon(r.candidate.id) }, { vm.onFixes(r, w.team) }, Modifier.weight(1f), rankOnly = w.best?.format?.rankOnly == true)
                                }
                                if (row.size < perRow) Spacer(Modifier.weight(1f))
                            }
                        }
                        item(key = "rule") { HonestyNote(WATCH_RULE, Capped) }
                    }
                }
            }
        }
    }
    fixes?.let { f ->
        FixesSheet(f, data, vm::onApply, { onOpenCounters(f.row.candidate.id, f.teamId); vm.onCloseFixes() }, vm::onCloseFixes)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WatchCard(
    row: WatchRow, data: GameData, trend: app.pokihelp.core.data.meta.MoverRow?, isNew: Boolean, onOpen: () -> Unit, onFixes: () -> Unit, modifier: Modifier,
    rankOnly: Boolean = false, // live data: a ladder rank, no share
) {
    val c = row.candidate
    val species = battleSpecies(data, c.threat.slot)
    val (answer, tone) = answerText(row.answers)
    PixelCard(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open ${c.threat.label}", onClick = onOpen)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (species != null) SpriteSlot(species.spriteId, species.types.first(), LocalDenseTokens.current.listSprite, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(breakAfterHyphen(c.threat.label), Modifier.realName(c.threat.label), style = MaterialTheme.pokiType.cardTitle)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    if (rankOnly) Text(usageValueText(c.threat.mon, rankOnly = true), style = MaterialTheme.pokiType.numberDense) else PercentText(c.threat.mon.usage)
                    trend?.let { TrendWord(it.kind, it.delta, places = it.places) } // falling threats say so too
                    if (isNew) StatusBadge("New on list", PixelIcons.sparkle, StatusTone.NEUTRAL)
                }
            }
        }
        FlowRow(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(answer, if (tone == StatusTone.BAD) PixelIcons.cross else PixelIcons.warn, tone, Modifier.weight(1f, fill = false))
            PixelButton("Find fixes", onFixes, style = PixelButtonStyle.Secondary, shorter = listOf("Fixes"), spokenText = "Fixes for ${c.threat.label}")
        }
    }
}

/** The usual set the duel used, in words: "Choice Scarf · Rough Skin · Earthquake, Dragon Claw, Rock Slide, Protect". */
internal fun setLine(data: GameData, threat: app.pokihelp.core.data.meta.ThreatSet): String {
    val s = threat.slot
    val parts = listOfNotNull(
        s.item?.let { data.itemsById[it]?.name ?: it }, s.ability?.let { data.abilitiesById[it]?.name ?: it },
        s.moves.filterNotNull().joinToString(", ") { data.movesById[it]?.name ?: it }.ifEmpty { null },
    )
    return parts.joinToString(" · ")
}

/** Spec 6.11 step 4: per weak STAB type, the brain's resisters, berries and swaps; then the counter finder. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FixesSheet(f: FixesUi, data: GameData, onApply: (Fix) -> Unit, onCounters: () -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss) {
    val threat = f.row.candidate.threat
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text("Fixes for ${threat.label}", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        Body("Its usual set: ${setLine(data, threat)}.")
        val groups = f.groups
        when {
            groups == null -> SkeletonBlock(Modifier.fillMaxWidth().height(120.dp))
            groups.isEmpty() -> Body("Your team isn't weak to its main attacks. Its build or Speed is the problem: see who can take it on.")
            else -> groups.forEach { g ->
                Text("Against its ${g.type} attacks", Modifier.padding(top = Spacing.xs).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
                if (g.fixes.isEmpty()) Body("No fixes found for ${g.type}.")
                g.fixes.forEach { fix ->
                    ActionRow(fix.button, { onApply(fix.fix) }, spokenButton = fix.spoken, below = { ReasonList(fix.reasons, max = 1) }) {
                        Text(fix.title, style = MaterialTheme.pokiType.body)
                    }
                }
            }
        }
        PixelButton("Find counters", onCounters, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.shield, spokenText = "Open counter finder")
    }
}
