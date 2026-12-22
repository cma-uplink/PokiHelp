package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.groupsShowSymbols
import app.pokihelp.core.designsystem.components.WEAKNESS_INSET
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.TrendChart
import androidx.compose.foundation.layout.height
import app.pokihelp.feature.meta.LADDER_NOTE
import app.pokihelp.feature.meta.ShareLineRow
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.meta.trendPoints
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.pro.TrendWord
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.pro.percentText
import app.pokihelp.core.designsystem.LabelSp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import app.pokihelp.core.designsystem.PixelLines
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.components.UsageBar
import app.pokihelp.core.designsystem.components.WeaknessGroup
import app.pokihelp.core.designsystem.components.formatPercent
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.components.firstFitting

/** Stats tab: level-50 values with bars, base column, BST, and the SP preview card. */
@Composable
internal fun StatsTab(state: DetailUiState, actions: DetailActions, onOpenAbility: (String) -> Unit) {
    Column {
        StatsContent(state, actions)
        AbilitiesTab(state.abilities, state.megaNotes, onOpenAbility) // the old Abilities tab sits under the stats (D9)
    }
}

@Composable
private fun StatsContent(state: DetailUiState, actions: DetailActions) {
    var info by rememberSaveable { mutableStateOf(false) }
    val selected = state.stats.first { it.stat == state.inputs.spStat }
    Column(Modifier.fillMaxWidth().padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Level 50 · Champions", Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("BASE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // A tight table: one 24dp-ish line per stat, then the total under a rule.
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { state.stats.forEach { StatLine(it) } }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Base stat total", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text("${state.bst}", style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.SemiBold)
        }
        SectionCard(
            "Stat Points", Modifier.padding(top = Rhythm.section - Rhythm.block),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ info = !info }, shape = PixelShapes.c4) {
                        PixelIcon(PixelIcons.info, if (info) "Hide what SP means" else "What are Stat Points?", size = Dense.glyphButton)
                    }
                    Text(spHeader(selected), style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium)
                }
            },
        ) {
            if (info) Text(spInfo(state.maxSpPerStat, state.maxSpTotal), style = MaterialTheme.typography.bodyMedium)
            // A compact segmented row (density pass; was six 48dp boxes); it splits into rows on its own when the width is short.
            SegmentedControl(
                Stat.entries.map { it.short }, state.inputs.spStat.ordinal, { actions.onSpStat(Stat.entries[it]) }, Modifier.fillMaxWidth(),
                contentDescriptions = Stat.entries.map(::statName),
            )
            SpSlider("SP", state.inputs.sp[state.inputs.spStat], actions::onSp, max = state.maxSpPerStat)
            if (state.inputs.spStat == Stat.HP) {
                Text("Natures never change HP.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                SegmentedControl(
                    listOf("−10%", "Neutral", "+10%"), natureMod(state.inputs.plus, state.inputs.minus, state.inputs.spStat) + 1,
                    { actions.onNatureMod(it - 1) }, Modifier.fillMaxWidth(),
                )
            }
            Text(spCaption(state.spLeft, state.maxSpTotal, state.nature), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun statName(s: Stat) = when (s) {
    Stat.HP -> "HP"; Stat.ATK -> "Attack"; Stat.DEF -> "Defense"
    Stat.SPA -> "Special Attack"; Stat.SPD -> "Special Defense"; Stat.SPE -> "Speed"
}

@Composable
private fun StatLine(row: StatRow) {
    val raised = row.value > row.zeroSp
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "${statName(row.stat)} ${row.value}, base ${row.base}" + (if (raised) ", raised from ${row.zeroSp}" else if (row.value < row.zeroSp) ", lowered from ${row.zeroSp}" else "") },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(row.stat.short, Modifier.widthIn(min = 36.dp), style = MaterialTheme.typography.bodyMedium)
        Text(
            "${row.value}", Modifier.widthIn(min = 36.dp), style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium,
            color = if (raised) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        )
        StatBar(row.zeroSp, row.value, Modifier.weight(1f))
        Text("${row.base}", Modifier.widthIn(min = 32.dp), style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
    }
}

/** Usage tab (pro spec 8.2/10): real ladder numbers for the app's format, the trend, sets and teammates, and tournament use. */
@Composable
internal fun UsageTab(usage: UsageView?, name: String, loading: Boolean = false) {
    if (loading) {
        SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).height(200.dp))
        return
    }
    if (usage == null) {
        EmptyState(BittoPose.Sleeping, "No usage stats yet", "Meta data hasn't loaded. Open the Meta tab and tap Check now.")
        return
    }
    val e = usage.entry
    var source by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        // The usage hero: the tonal hero card, not gold (gold is only selection and the primary action).
        PixelCard(kind = CardKind.Hero) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (e == null) {
                    Text("No usage data yet", style = MaterialTheme.typography.titleMedium)
                    if (usage.notInLiveList) Text(NOT_IN_LIVE_LIST, style = MaterialTheme.typography.bodyMedium)
                    else Text("$name isn't in the ${usage.formatName} numbers. It may be new in this regulation or rarely used.", style = MaterialTheme.typography.bodyMedium)
                } else if (usage.rankOnly) { // live ladder data: a rank, never a made-up 0%
                    Text("#${e.rank} on the ${usage.formatName} ladder", style = MaterialTheme.typography.titleMedium)
                } else {
                    Text("Used on ${percentText(e.usage)} of ${usage.formatName} teams", style = MaterialTheme.typography.titleMedium)
                    Text(usageSummary(e), style = MaterialTheme.typography.bodyMedium)
                    e.mover?.let { TrendWord(it.kind, it.delta, places = it.places) }
                }
            }
        }
        SourceLine(usage.label, usage.source, usage.url)
        // The live source line already says its day.
        HonestyNote(
            (if (usage.notInLiveList) listOfNotNull(usage.regulationNote) // no shares follow, so no note about them
            else if (usage.rankOnly) listOfNotNull(LIVE_SHARES_NOTE, usage.regulationNote)
            else listOfNotNull(LADDER_NOTE, usage.regulationNote, "Updated ${dateText(usage.updated)}.")).joinToString(" "),
        )
        if (e == null) return@Column
        SegmentedControl(listOf("Ladder", "Tournament"), source, { source = it }, Modifier.fillMaxWidth())
        if (source == 1) {
            TournamentUse(usage.tour, name)
            return@Column
        }
        UsageTrend(e)
        ShareCard("Items", e.items.take(usageCap(UsageCard.ITEMS) ?: e.items.size), e.otherItems.takeIf { it > 0.001 }?.let { "Other items" to it })
        ShareCard("Abilities", e.abilities)
        ShareCard("Moves", e.moves)
        ShareCard("Stat Point spreads", e.spreads.take(usageCap(UsageCard.SPREADS) ?: e.spreads.size), e.otherSpreads.takeIf { it > 0.001 }?.let { "Other spreads" to it })
        ShareCard("Common teammates", e.teammates.take(usageCap(UsageCard.TEAMMATES) ?: e.teammates.size), sprites = true)
    }
}

/** "Rank 1 on the ladder · last month 35.6% · lead share 8.0%". */
internal fun usageSummary(e: UsageEntry): String = listOfNotNull(
    "Rank ${e.rank} on the ladder",
    e.prevUsage?.let { "last month ${percentText(it)}" } ?: "not used last month",
    e.lead?.let { "lead share ${percentText(it)}" },
).joinToString(" · ")

@Composable
private fun UsageTrend(e: UsageEntry) {
    val points = trendPoints(e.trend) ?: return
    val months = e.months.takeLast(points.size)
    val max = points.max().takeIf { it > 0 } ?: return
    val from = months.firstOrNull()?.let(::monthText).orEmpty()
    val to = months.lastOrNull()?.let(::monthText).orEmpty()
    SectionCard("Usage trend") {
        TrendChart(points.map { (it / max * 0.9).toFloat() }, "Usage trend: ${percentText(points.first())} in $from, ${percentText(points.last())} in $to")
        Text(
            "$from to $to · high ${percentText(max)} · now ${percentText(points.last())}",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val changed = e.regChanges.filter { it in months && it != months.first() }
        if (changed.isNotEmpty()) HonestyNote("The regulation changed in ${changed.joinToString(", ") { monthText(it) }}.")
    }
}

@Composable
private fun ShareCard(title: String, lines: List<ShareLine>, other: Pair<String, Double>? = null, sprites: Boolean = false) {
    if (lines.isEmpty()) return
    SectionCard(title) {
        lines.forEach { l -> ShareLineRow(l.label, l.p, spriteId = l.spriteId.takeIf { sprites }, type = l.type) }
        other?.let { (label, p) -> ShareLineRow(label, p) }
    }
}

@Composable
private fun TournamentUse(tour: TourPresence?, name: String) {
    if (tour == null) {
        EmptyState(BittoPose.Sleeping, "No tournament numbers here", "Tournament teams are Doubles only. Switch to Doubles at the top to see them.")
        return
    }
    SectionCard("Top teams") {
        Text(
            if (tour.teams == 0) "$name isn't on any of the ${tour.ofTeams} top teams in the latest tournaments."
            else "On ${tour.teams} of ${tour.ofTeams} top teams, in ${tour.events} ${if (tour.events == 1) "event" else "events"}.",
            style = MaterialTheme.typography.bodyMedium,
        )
        tour.best.forEach { Text(it, style = MaterialTheme.pokiType.body) }
        HonestyNote("From Limitless tournament results. The Meta tab's Teams list has every team.")
    }
}

/** The counter finder runs this Pokémon against the user's team; Matchups shows its type weaknesses. */
@Composable
private fun CountersTab(name: String, onOpenCounters: () -> Unit) {
    EmptyState(
        BittoPose.Thinking, "Who beats $name?",
        "The counter finder runs $name against your team, counting abilities, items and Speed. Matchups shows its type weaknesses.",
        action = {
            PixelButton("Find counters", onOpenCounters, icon = PixelIcons.shield, spokenText = "Open counter finder")
        },
    )
}

/** Spec 6.2 matchups; abilities count only when every ability the species can have does it ([ABILITY_RULE_NOTE]). */
@Composable
internal fun MatchupsTab(groups: List<Pair<Double, List<String>>>, name: String, onOpenCounters: () -> Unit) {
    Column {
        MatchupsContent(groups, name)
        CountersTab(name, onOpenCounters) // the counter finder card sits under the type weaknesses (D18)
    }
}

@Composable
private fun MatchupsContent(groups: List<Pair<Double, List<String>>>, name: String) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(screenPadding())) {
    val symbols = groupsShowSymbols(groups.map { it.second }, maxWidth - WEAKNESS_INSET) // the same in every group
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        Text("Damage taken by $name", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        groups.forEach { (m, types) -> WeaknessGroup(m, types, symbols = symbols) }
        val neutral = ALL_TYPES.size - groups.sumOf { it.second.size }
        Text(
            "Neutral (×1) from the other $neutral types. $ABILITY_RULE_NOTE",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    }
}
