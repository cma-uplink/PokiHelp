package app.pokihelp.feature.meta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.DenseTableRow
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.pro.trendSpoken
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.ui.LocalAppContainer

const val WATCH_NOTE = "Rising and popular Pokémon your team has one answer or none to."
const val WATCH_RULE = "An answer wins the duel against the threat's most used set: it KOs in fewer turns, or in as many and moves first. " +
    "A move that charges takes two turns. " +
    "A speed tie counts half."
/** The risers just past the list. */
const val ALSO_WATCH = "Also watch"
const val NO_GAPS = "No gaps found"
const val NO_TEAM_TITLE = "No team yet"
const val NO_TEAM_BODY = "Build one to see its threats"
const val WATCH_EMPTY_TEAM = "Add Pokémon to see their threats"
const val FIX_NOTHING = "No single change fixes this."
const val FIX_SEARCHING = "Looking for more…"
/** The longer search found a change while the first ones were on screen. */
const val FIX_LATE = "One more change found"
const val FIX_ENDED = "No other change found"
const val FIND_COUNTERS = "Find counters"

/** The list as it is shown: what nothing answers first, then by usage. */
internal fun watchOrder(rows: List<WatchRow>): List<WatchRow> =
    rows.sortedWith(compareBy({ if (it.answers.isEmpty()) 0 else 1 }, { it.candidate.threat.mon.rank }, { it.candidate.id }))

/** The Watchlist tab (M6): whose team, its threats with too few answers, the next risers and the source. */
@Composable
internal fun WatchlistTab(
    vm: MetaViewModel, s: MetaState, data: GameData, list: LazyListState, checking: Boolean, writing: Boolean,
    onOpenPokemon: (String) -> Unit, onOpenTeam: (String) -> Unit, onOpenThreats: (team: String) -> Unit, onOpenCounters: (threat: String, team: String) -> Unit,
) {
    val watch by vm.watch.collectAsStateWithLifecycle()
    val teams by vm.teamList.collectAsStateWithLifecycle()
    val fixes by vm.fixes.collectAsStateWithLifecycle()
    // Previews and screenshot tests have no app container, and no live sets to load.
    val container = if (LocalInspectionMode.current) null else LocalAppContainer.current
    // The tab was opened: live sets for the top list and for the ladder's risers, which may sit outside it.
    val risers = remember(s.liveMovers) { s.liveMovers?.sections?.let { it.rising + it.new }?.map { it.id }.orEmpty() }
    LaunchedEffect(container, data, s.doubles, risers) { container?.let { loadWhenRanked(it.meta, it.appScope, data, s.doubles, TOP_THREATS, risers) } }
    WatchlistContent(
        watch, s, data, teams, list, checking, writing, vm::onCheck, vm::onTeam, { r, w -> vm.onFixes(r, w.team) }, { vm.onNewTeam(onOpenTeam) }, onOpenPokemon, onOpenTeam, onOpenThreats,
    )
    fixes?.let { f -> FixesSheet(f, data, vm::onApply, { onOpenCounters(f.row.candidate.id, f.teamId); vm.onCloseFixes() }, vm::onCloseFixes, vm::onShowLate) }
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

/** The usual set the duel used: "Salamencite · Modest · Draco Meteor, Hyper Voice, Tailwind, Protect". */
internal fun setLine(data: GameData, threat: app.pokihelp.core.data.meta.ThreatSet): String {
    val s = threat.slot
    return listOfNotNull(
        s.item?.let { data.itemsById[it]?.name ?: it }, s.nature.displayName,
        s.moves.filterNotNull().joinToString(", ") { data.movesById[it]?.name ?: it }.ifEmpty { null },
    ).joinToString(" · ")
}

/** The Fix sheet (M6b): the threat's usual set, the ways to answer it with what each gains and costs, and the counter finder. No gold: no way is the main one. */
@Composable
internal fun FixesSheet(f: FixesUi, data: GameData, onApply: (FixOption) -> Unit, onCounters: () -> Unit, onDismiss: () -> Unit, onShowLate: () -> Unit = {}) {
    val threat = f.row.candidate.threat
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    PixelBottomSheet(onDismiss, title = "Fix ${threat.label}") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(bottom = 8.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                battleSpecies(data, threat.slot)?.let { SpriteSlot(it.spriteId, it.types.first(), Dense.listSprite, contentDescription = null) }
                Column(Modifier.weight(1f)) {
                    Text("Usual set", style = MaterialTheme.pokiType.caption, color = soft)
                    Text(setLine(data, threat), style = MaterialTheme.pokiType.body)
                }
            }
            PixelDivider()
            val options = f.options
            if (options == null || (options.isEmpty() && f.searching)) SkeletonRows(count = 3)
            else {
                if (options.isEmpty()) Body(FIX_NOTHING, Modifier.padding(vertical = 14.dp))
                options.forEach { o -> FixRow(o, data) { onApply(o) }; PixelDivider() }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onCounters), verticalAlignment = Alignment.CenterVertically) {
                Text(FIND_COUNTERS, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
                PixelGlyph(Glyphs.chevronRight, tint = soft)
            }
            // Last and always there once the search began, so nothing under a finger moves when it ends; the late change joins the list only when asked.
            if (!options.isNullOrEmpty() && (f.searching || f.ended)) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Body(if (f.late != null) FIX_LATE else if (f.searching) FIX_SEARCHING else FIX_ENDED, Modifier.weight(1f))
                if (f.late != null) TextLink("Show", onShowLate, spoken = "Show the other change")
            }
        }
    }
}

/** One way to answer the threat: who changes and the points it gains, what goes for what comes, what it gives up, and its button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FixRow(o: FixOption, data: GameData, onApply: () -> Unit) {
    val t = MaterialTheme.pokiType
    val sp = data.speciesById[o.speciesId]
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 9.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SpriteSlot(sp?.spriteId, sp?.types?.firstOrNull() ?: "normal", 32.dp, contentDescription = null)
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(o.name, Modifier.weight(1f), style = t.cardTitle)
                o.gain?.let { val (text, up) = gainText(it); ChangeNumber(text, up, Modifier.semantics { contentDescription = "$text points" }, t.label) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                o.before?.let {
                    Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PixelGlyph(Glyphs.arrowRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(o.after, style = t.body, fontWeight = FontWeight.SemiBold)
            }
            o.cost?.let { cost ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelGlyph(Glyphs.problem, height = 9.dp, Modifier.padding(top = 2.dp), tint = statusInk(StatusTone.BAD))
                    Text(cost, style = t.caption)
                }
            }
        }
        PixelButton(o.button, onApply, Modifier.offset(y = (-4).dp).widthIn(min = 76.dp), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = o.spoken)
    }
}
