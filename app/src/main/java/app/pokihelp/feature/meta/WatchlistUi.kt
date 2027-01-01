package app.pokihelp.feature.meta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.DenseTableRow
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.pro.trendSpoken
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.ui.LocalAppContainer

const val WATCH_NOTE = "Rising and popular Pokémon that only one of yours beats, or nobody."
const val WATCH_RULE = "An answer wins the duel against the threat's most used set: it KOs in fewer turns, or in as many and moves first. " +
    "A move that charges takes two turns. " +
    "A speed tie counts half."
/** The risers just past the list. */
const val ALSO_WATCH = "Also watch"
const val NO_GAPS = "No gaps found"
const val NO_TEAM_TITLE = "No team yet"
const val NO_TEAM_BODY = "Build one to see its threats"
const val WATCH_EMPTY_TEAM = "Add Pokémon to see their threats"

/** The list as it is shown: what nothing answers first, then by usage. */
internal fun watchOrder(rows: List<WatchRow>): List<WatchRow> =
    rows.sortedWith(compareBy({ if (it.answers.isEmpty()) 0 else 1 }, { it.candidate.threat.mon.rank }, { it.candidate.id }))

/** The Watchlist tab (M6): whose team, its threats with too few answers, the next risers and the source. */
@Composable
internal fun WatchlistTab(
    vm: MetaViewModel, s: MetaState, data: GameData, list: LazyListState, checking: Boolean, writing: Boolean,
    onOpenPokemon: (String) -> Unit, onOpenTeam: (String) -> Unit, onOpenThreats: (team: String) -> Unit, onFix: (teamId: String, problem: BuilderProblem) -> Unit,
) {
    val watch by vm.watch.collectAsStateWithLifecycle()
    val teams by vm.teamList.collectAsStateWithLifecycle()
    // Previews and screenshot tests have no app container, and no live sets to load.
    val container = if (LocalInspectionMode.current) null else LocalAppContainer.current
    // The tab was opened: live sets for the top list and for the ladder's risers, which may sit outside it.
    val risers = remember(s.liveMovers) { s.liveMovers?.sections?.let { it.rising + it.new }?.map { it.id }.orEmpty() }
    LaunchedEffect(container, data, s.doubles, risers) { container?.let { loadWhenRanked(it.meta, it.appScope, data, s.doubles, TOP_THREATS, risers) } }
    WatchlistContent(
        watch, s, data, teams, list, checking, writing, vm::onCheck, vm::onTeam, { r, w -> onFix(w.team.id, BuilderProblem.Foe(r.candidate.id, r.candidate.threat.slot)) }, { vm.onNewTeam(onOpenTeam) }, onOpenPokemon, onOpenTeam, onOpenThreats,
    )
}

@Composable
internal fun WatchlistContent(
    watch: WatchUi, s: MetaState, data: GameData, teams: List<app.pokihelp.core.data.Team>, list: LazyListState, checking: Boolean, writing: Boolean, onCheck: () -> Unit,
    onTeam: (String) -> Unit, onFix: (WatchRow, WatchUi.Ready) -> Unit, onNewTeam: () -> Unit, onOpenPokemon: (String) -> Unit, onOpenTeam: (String) -> Unit, onOpenThreats: (String) -> Unit,
) {
    val liveDay = (watch as? WatchUi.Ready)?.best?.updated
    val notes = listOf(WATCH_NOTE, WATCH_RULE)
    val info = liveDay?.let { liveInfo(it, s.doubles, s.liveMovers?.since, notes) } ?: usageInfo(s, notes)
    var about by rememberSaveable { mutableStateOf(false) }
    MetaList(list, gap = 0.dp) {
        when (val w = watch) {
            WatchUi.Loading -> item { SkeletonRows(Capped, count = 6) }
            WatchUi.NoTeams -> item {
                EmptyState(BittoPose.NoTeams, NO_TEAM_TITLE, NO_TEAM_BODY, Capped) { PixelButton("New team", onNewTeam, icon = PixelIcons.plus, enabled = !writing) }
            }
            WatchUi.NoUsage -> item { MetaLoadProblem(checking, onCheck) }
            is WatchUi.Problem -> item { EmptyState(BittoPose.Error, w.title, w.body, Capped) }
            is WatchUi.Ready -> {
                val filled = w.team.slots.any { it.speciesId != null }
                item(key = "teams") {
                    Row(Capped.padding(bottom = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        TeamPickerRow(teams, w.team.id, onTeam, Modifier.weight(1f))
                        if (info != null) MetaHelp { about = true }
                    }
                }
                when {
                    !filled -> item(key = "empty") { WatchEmptyTeam(w.team.name, { onOpenTeam(w.team.id) }, Capped) }
                    w.rows.isEmpty() -> item(key = "clear") {
                        Column(Capped) {
                            MetaStatusLine(NO_GAPS, glyph = Glyphs.check, tone = StatusTone.GOOD, style = MaterialTheme.pokiType.cardTitle)
                            PixelDivider()
                        }
                    }
                    else -> watchOrder(w.rows).forEachIndexed { i, r ->
                        item(key = "row-${r.candidate.id}") {
                            // Live rows take their change from live history only, never from the Smogon file.
                            val trend = if (liveDay != null) w.trends.firstOrNull { it.mon.id == r.candidate.id } else s.format?.let { trendOf(it, r.candidate.threat.mon) }
                            Column(Capped) {
                                if (i > 0) PixelDivider()
                                WatchRowItem(r, data, trend, r.candidate.id in w.newIds, { onOpenThreats(w.team.id) }) { onFix(r, w) }
                            }
                        }
                    }
                }
                if (filled) {
                    val next = alsoWatch(risersOf(s, live = liveDay != null), w.rows.mapTo(HashSet()) { it.candidate.id } + w.team.slots.mapNotNull { it.speciesId })
                    if (next.isNotEmpty()) item(key = "also") { AlsoWatch(next, onOpenPokemon, Capped.padding(top = if (w.rows.isEmpty()) 8.dp else 12.dp)) }
                }
            }
        }
        // No source while loading: the Smogon line flashed before a live list replaced it. Without a team there is nothing it is about.
        val words = liveDay?.let(::liveWords) ?: s.file?.let { fileWords(it.label, it.generatedAt) }
        if (watch is WatchUi.Ready && words != null) item(key = "credit") { MetaSourceLine(words.text, { about = true }, Capped.padding(top = 12.dp), words.spoken) }
    }
    if (about && info != null) SourceInfoSheet(info, checking, onCheck) { about = false }
}

/** The chosen team has no Pokémon yet. The mascot, one line, and the one action: open that team to add some. */
@Composable
internal fun WatchEmptyTeam(teamName: String, onOpenTeam: () -> Unit, modifier: Modifier = Modifier) {
    val name = teamName.ifBlank { "team" }
    EmptyState(BittoPose.NoTeams, WATCH_EMPTY_TEAM, null, modifier) {
        PixelButton("Open $name", onOpenTeam, shorter = listOf("Open team"), spokenText = "Open $name to add Pokémon")
    }
}

/**
 * One threat: its name with its rank and change, how many answers the team has, and "Fix". The row opens the team's Threats tab and a
 * long press peeks the Pokémon.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WatchRowItem(row: WatchRow, data: GameData, trend: MoverRow?, isNew: Boolean, onOpen: () -> Unit, onFix: () -> Unit) {
    val c = row.candidate
    val t = MaterialTheme.pokiType
    val species = battleSpecies(data, c.threat.slot)
    val (answer, tone) = answerText(row.answers)
    val spoken = listOfNotNull(c.threat.label, "rank ${c.threat.mon.rank}", trend?.let { trendSpoken(it.kind, it.delta, it.places) }, "new on the list".takeIf { isNew }, answer).joinToString(", ")
    Row(Modifier.fillMaxWidth().heightIn(min = 59.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.weight(1f).heightIn(min = 59.dp).pixelClickable(role = Role.Button, onClickLabel = "Open Threats", onClick = onOpen).peekOnRow(species?.spriteId)
                .clearAndSetSemantics { contentDescription = spoken }.padding(top = 6.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (species != null) SpriteSlot(species.spriteId, species.types.first(), Dense.listSprite, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(c.threat.label, style = t.cardTitle)
                    Text("#${c.threat.mon.rank}", style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    trend?.let { MoverChange(it) } // falling threats say so too
                    if (isNew) StatusBadge("New on list", PixelIcons.sparkle, StatusTone.NEUTRAL)
                }
                StatusBadge(answer, tone)
            }
        }
        // Narrower than 48dp: without the layout's own minimum its drawn edge stands on the content's edge, and the touch area still reaches 48dp.
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            PixelButton("Fix", onFix, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Fix ${c.threat.label}")
        }
    }
}

/** The risers the Watchlist may suggest next: a [live] list takes live movers (ladder places) only, never Smogon's months; else Smogon's risers. */
internal fun risersOf(s: MetaState, live: Boolean): List<UsageRow> = if (live) s.liveMovers?.sections?.rising.orEmpty() else s.movers.rising

/** The first [n] of [risers] not already shown ([shown]: listed threats and the team's own members), best rank first. */
internal fun alsoWatch(risers: List<UsageRow>, shown: Set<String>, n: Int = 3): List<UsageRow> =
    risers.filter { it.id !in shown }.sortedWith(compareBy({ it.mon.rank }, { it.id })).take(n)

/** "Also watch": sprite, name, rank and change for each riser; a tap opens the Pokémon. */
@Composable
private fun AlsoWatch(rows: List<UsageRow>, onOpen: (String) -> Unit, modifier: Modifier) = Column(modifier) {
    SectionLabel(ALSO_WATCH, Modifier.padding(bottom = 1.dp))
    rows.forEach { r ->
        DenseTableRow(r.name, r.species.types.first(), r.species.spriteId, r.spoken, { onOpen(r.id) }, height = 48.dp, onClickLabel = "Open ${r.name}") {
            Text("#${r.mon.rank}", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            Box(Modifier.widthIn(min = with(LocalDensity.current) { 48.sp.toDp() }), contentAlignment = Alignment.CenterEnd) { r.mover?.let { MoverChange(it) } }
        }
        PixelDivider()
    }
}

