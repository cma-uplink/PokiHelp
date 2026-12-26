package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.pro.TrendWord
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.ActionRow
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.calc.FitText
import app.pokihelp.ui.LocalAppContainer
import kotlin.math.roundToLong

const val WATCH_NOTE = "Rising and popular Pokémon your team has one answer or none to."
const val WATCH_EMPTY = "Your team has 2 or more answers to every rising threat."
/** UI wave B35: the risers just past the list, by rank only. */
const val ALSO_WATCH = "Also watch: next 3 risers"

const val WATCH_RULE = "An answer wins the duel against the threat's most used set: it KOs in fewer turns, or in as many and moves first. " +
    "A move that charges takes two turns. " +
    "A speed tie counts half."

/** Spec 8.2 Watchlist (frame 53): team dropdown, the note, one card of threat rows with their answers, and a Fixes sheet. */
@Composable
internal fun WatchlistTab(
    vm: MetaViewModel, s: MetaState, data: GameData, list: LazyListState, checking: Boolean, writing: Boolean,
    onOpenPokemon: (String) -> Unit, onOpenTeam: (String) -> Unit, onOpenCounters: (threat: String, team: String) -> Unit,
) {
    val watch by vm.watch.collectAsStateWithLifecycle()
    val teams by vm.teamList.collectAsStateWithLifecycle()
    val fixes by vm.fixes.collectAsStateWithLifecycle()
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    // Previews and screenshot tests have no app container, and no live sets to load.
    val container = if (androidx.compose.ui.platform.LocalInspectionMode.current) null else LocalAppContainer.current
    // The tab was opened: live sets for the top list and for the ladder's risers, which may sit outside it.
    val risers = remember(s.liveMovers) { s.liveMovers?.sections?.let { it.rising + it.new }?.map { it.id }.orEmpty() }
    LaunchedEffect(container, data, s.doubles, risers) { container?.let { loadWhenRanked(it.meta, it.appScope, data, s.doubles, TOP_THREATS, risers) } }
    val liveDay = (watch as? WatchUi.Ready)?.best?.updated
    MetaList(list) {
        when (val w = watch) {
            WatchUi.Loading -> item { SkeletonRows(Capped, count = 3) }
            WatchUi.NoTeams -> item {
                EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team to see its watchlist.", Capped) {
                    PixelButton("New team", { vm.onNewTeam(onOpenTeam) }, icon = PixelIcons.plus, enabled = !writing, spokenText = "Make a team")
                }
            }
            WatchUi.NoUsage -> item { MetaLoadProblem(checking, vm::onCheck) }
            is WatchUi.Problem -> item { EmptyState(BittoPose.Error, w.title, w.body, Capped) }
            is WatchUi.Ready -> {
                val filled = w.team.slots.any { it.speciesId != null }
                // UI wave A4: the "?" (what the list is, the source, the duel rule, Check data); the credit is the tab's footer.
                // Owner rule (2026-12-26, no wasted space): the "?" sits beside the team picker and the note is behind it, not a line of its own.
                item(key = "teams") {
                    Row(Capped, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        TeamPickerRow(teams, w.team.id, vm::onTeam, Modifier.weight(1f))
                        val notes = listOf(WATCH_NOTE, WATCH_RULE)
                        if (filled) (if (liveDay != null) liveInfo(notes) else usageInfo(s, notes))?.let { MetaHelp(it, checking, vm::onCheck) }
                    }
                }
                when {
                    !filled -> item(key = "empty") { WatchEmptyTeam(w.team.name, { onOpenTeam(w.team.id) }, Capped) }
                    w.rows.isEmpty() -> item(key = "clear") { EmptyState(BittoPose.Happy, "No gaps found", WATCH_EMPTY, Capped) }
                    else -> item(key = "rows") {
                        // One card holds every row (frame 53), a line between them; Expanded puts two side by side.
                        MetaBox(Capped, vertical = 0.dp) {
                            w.rows.chunked(perRow).forEachIndexed { i, row ->
                                if (i > 0) PixelDivider()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    row.forEach { r ->
                                        // Live rows take their trend from live history only, never from the Smogon file.
                                        val trend = if (liveDay != null) w.trends.firstOrNull { it.mon.id == r.candidate.id } else s.format?.let { trendOf(it, r.candidate.threat.mon) }
                                        WatchRowItem(
                                            r, data, trend, r.candidate.id in w.newIds, rankOnly = w.best?.format?.rankOnly == true,
                                            { onOpenPokemon(r.candidate.id) }, { vm.onFixes(r, w.team) }, Modifier.weight(1f),
                                        )
                                    }
                                    if (row.size < perRow) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                // UI wave B35: the next risers off the list, rank only, so the tab says what to keep an eye on next.
                if (filled) {
                    val next = alsoWatch(risersOf(s, live = liveDay != null), w.rows.mapTo(HashSet()) { it.candidate.id } + w.team.slots.mapNotNull { it.speciesId })
                    if (next.isNotEmpty()) item(key = "also") { AlsoWatch(next, onOpenPokemon, Capped) }
                }
            }
        }
        // No credit while loading: the Smogon line flashed before a live list replaced it.
        if (watch != WatchUi.Loading) creditFooter {
            liveDay?.let { LiveRanksHeader(it, s.doubles, checking, vm::onCheck, notes = listOf(WATCH_RULE), help = false) }
                ?: UsageHeader(s, checking, vm::onCheck, notes = listOf(WATCH_RULE), help = false)
        }
    }
    fixes?.let { f ->
        FixesSheet(f, data, vm::onApply, { onOpenCounters(f.row.candidate.id, f.teamId); vm.onCloseFixes() }, vm::onCloseFixes)
    }
}

/** Wave 3 item 14: the chosen team has no Pokémon yet. Bitto, one line, and the one action: open that team to add some. */
@Composable
internal fun WatchEmptyTeam(teamName: String, onOpenTeam: () -> Unit, modifier: Modifier = Modifier) {
    val name = teamName.ifBlank { "team" }
    EmptyState(BittoPose.NoTeams, WATCH_EMPTY_TEAM, null, modifier) {
        PixelButton("Open $name", onOpenTeam, shorter = listOf("Open team"), spokenText = "Open $name to add Pokémon")
    }
}

const val WATCH_EMPTY_TEAM = "Add Pokémon to see their threats"

/** The row's number (Q96 b): "#1 · 41.4%", or "#3" for a live row, which has no share. */
internal fun watchValueText(m: UsageMon, rankOnly: Boolean): String = "#${m.rank}" + if (rankOnly) "" else " · " + percentText(m.usage)

/**
 * One watchlist row (frame 53): sprite, the name with its rank, share, trend and "New on list", the answer under it, and
 * "Find fixes". UI wave B35: the whole row opens the fixes, as the button does; the sprite opens the Pokémon. The name stays on
 * one line and shrinks, then ends in "…".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WatchRowItem(
    row: WatchRow, data: GameData, trend: MoverRow?, isNew: Boolean, rankOnly: Boolean, onOpen: () -> Unit, onFixes: () -> Unit, modifier: Modifier,
) {
    val c = row.candidate
    val dense = LocalDenseTokens.current
    val t = MaterialTheme.pokiType
    val colors = MaterialTheme.colorScheme
    val species = battleSpecies(data, c.threat.slot)
    val (answer, tone) = answerText(row.answers)
    val bad = tone == StatusTone.BAD
    Row(
        modifier.heightIn(min = maxOf(56.dp, dense.spriteRowMin)) // owner rule: 56 dp (72 before), the floor in Pro mode too
            .pixelClickable(role = Role.Button, onClickLabel = "Fixes for ${c.threat.label}", onClick = onFixes).peekOnRow(species?.spriteId),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (species != null) Box(
            Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Open ${c.threat.label}", onClick = onOpen)
                .semantics { contentDescription = "Open ${c.threat.label}" },
            contentAlignment = Alignment.Center,
        ) { SpriteSlot(species.spriteId, species.types.first(), dense.listSprite, contentDescription = null) }
        Column(Modifier.weight(1f).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                FitText(c.threat.label, t.body, Modifier.realName(c.threat.label), fontWeight = FontWeight.SemiBold)
                Text(watchValueText(c.threat.mon, rankOnly), style = t.numberDense, fontWeight = FontWeight.Normal, color = colors.onSurfaceVariant, maxLines = 1, softWrap = false)
                trend?.let { TrendWord(it.kind, it.delta, places = it.places) } // falling threats say so too
                if (isNew) StatusBadge("New on list", PixelIcons.sparkle, StatusTone.NEUTRAL)
            }
            // The answer is a sentence naming the members, so it wraps at words like today's badge did ("No answer" stays, M12).
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusMark(tone, size = 14.dp) // wave 3 item 7: ▲ red or ! amber, as StatusBadge
                Text(answer, Modifier.weight(1f, fill = false), style = t.body, fontWeight = FontWeight.Medium, color = colors.onSurface)
            }
        }
        PixelButton("Find fixes", onFixes, style = PixelButtonStyle.Secondary, shorter = listOf("Fixes"), spokenText = "Fixes for ${c.threat.label}")
    }
}

/** The risers the Watchlist may suggest next: a [live] list takes live movers (ladder places) only, never Smogon's months; else Smogon's risers. */
internal fun risersOf(s: MetaState, live: Boolean): List<UsageRow> = if (live) s.liveMovers?.sections?.rising.orEmpty() else s.movers.rising

/** UI wave B35: the first [n] of [risers] not already shown ([shown]: listed threats and the team's own members), best rank first. */
internal fun alsoWatch(risers: List<UsageRow>, shown: Set<String>, n: Int = 3): List<UsageRow> =
    risers.filter { it.id !in shown }.sortedWith(compareBy({ it.mon.rank }, { it.id })).take(n)

/** "#14 · ▲ 3 places" for a live riser, "#14" for a Smogon one: rank only, never a share. */
internal fun alsoWatchValue(row: UsageRow): String =
    "#${row.mon.rank}" + (row.mover?.takeIf { row.rankOnly && it.places }?.let { m ->
        val n = kotlin.math.abs(m.delta).roundToLong()
        " · ▲ $n ${if (n == 1L) "place" else "places"}"
    } ?: "")

/** The "Also watch" card: sprite, name and rank for each riser; a tap opens the Pokémon. */
@Composable
private fun AlsoWatch(rows: List<UsageRow>, onOpen: (String) -> Unit, modifier: Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    Text(ALSO_WATCH, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.eyebrow, color = MaterialTheme.colorScheme.onSurfaceVariant)
    MetaBox(vertical = 0.dp) {
        rows.forEachIndexed { i, r ->
            if (i > 0) PixelDivider()
            val value = alsoWatchValue(r)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Open ${r.name}") { onOpen(r.id) }
                    .peekOnRow(r.species.spriteId).clearAndSetSemantics { contentDescription = "${r.name}, rank ${value.removePrefix("#").replace(" · ", ", ")}" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SpriteSlot(r.species.spriteId, r.species.types.first(), LocalDenseTokens.current.listSprite, contentDescription = null)
                FitText(r.name, MaterialTheme.pokiType.body, Modifier.weight(1f).realName(r.name), fontWeight = FontWeight.SemiBold)
                Text(value, style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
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
            groups == null -> SkeletonCard(lines = 3)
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
