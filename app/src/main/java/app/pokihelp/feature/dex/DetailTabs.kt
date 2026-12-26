package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.peekOnRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.feature.teams.NatureField
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.NatureGrid
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.statMark
import app.pokihelp.core.designsystem.components.BarSegmentKind
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.feature.ranked.OneLineText
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.groupsShowSymbols
import app.pokihelp.core.designsystem.components.multiplierSpoken
import app.pokihelp.core.designsystem.components.weaknessLabel
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.feature.pro.SourceLine

/** "Weak", "Resists" or "Immune": the word beside a multiplier badge. */
internal fun multiplierWord(m: Double): String = weaknessLabel(m).second

/** B10: what the closed "Try a spread" row says it holds: nothing set yet, or the SP spent and the nature picked. */
internal fun spreadSummary(spent: Int, maxTotal: Int, nature: Nature?): String = when {
    spent == 0 && nature == null -> "SP and nature"
    else -> listOfNotNull(if (spent > 0) "$spent of $maxTotal SP" else null, nature?.displayName).joinToString(" · ")
}

/** B10: "Try a spread  12 of 66 SP · Adamant  ▾", one 48 dp row that opens and closes the Stat Points section. */
@Composable
private fun TrySpreadRow(open: Boolean, summary: String, onToggle: () -> Unit) {
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .pixelClickable(role = Role.Button, onClickLabel = if (open) "Close" else "Open", onClick = onToggle)
            .semantics(mergeDescendants = true) { stateDescription = if (open) "Open" else "Closed" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Try a spread", style = t.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false)
        OneLineText(summary, Modifier.weight(1f), style = t.body, color = ink, textAlign = TextAlign.End)
        PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null, tint = ink)
    }
}

/**
 * Stats tab: level-50 values with bars, base column and the total, then the team slot editor's sections, each under a divider:
 * Stat Points (the SP spent and a "?" in the label, the stat picker, the slider, the nature field) and the abilities (D9).
 * B10: the Stat Points section sits behind "Try a spread ▾", closed by default; the stat block above shows what it changes.
 */
@Composable
internal fun StatsTab(state: DetailUiState, actions: DetailActions, onBuildAround: (() -> Unit)? = null, onOpenAbility: (String) -> Unit) {
    var natureOpen by rememberSaveable { mutableStateOf(false) }
    var spreadOpen by rememberSaveable { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        StatBlock(state.stats)
        Column {
            PixelDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 35.dp).clearAndSetSemantics { contentDescription = totalSpoken(state.bst) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OneLineText("Total", Modifier.width(STAT_NAME_WIDTH), style = t.body.copy(fontWeight = FontWeight.SemiBold))
                OneLineText("${state.bst}", Modifier.width(STAT_NUMBER_WIDTH), style = t.numberDense.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.End)
            }
        }
        // Build around (2026-12-25), under the stats it is about (the audit: an answer before a control).
        if (onBuildAround != null) PixelButton(
            "Build a team around it", onBuildAround, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.teams,
            maxLines = 1, shorter = listOf("Build around it"), spokenText = "Build a team around ${state.name}",
        )
        PixelDivider()
        // B10: the editor's Stat Points section, behind one row; the stat block above already shows each stat's SP part and its new value.
        Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
            TrySpreadRow(spreadOpen, spreadSummary(state.maxSpTotal - state.spLeft, state.maxSpTotal, state.inputs.picked ?: state.nature)) { spreadOpen = !spreadOpen }
            if (spreadOpen) {
                SectionLabel("Stat Points") {
                    Text(spSpent(state.maxSpTotal - state.spLeft, state.maxSpTotal), style = t.numberDense)
                    HelpButton(spHelp(state.maxSpPerStat, state.maxSpTotal), boxed = false)
                }
                // A compact segmented row; it splits into rows on its own when the width is short.
                SegmentedControl(
                    Stat.entries.map { it.short + statMark(it, state.inputs.plus, state.inputs.minus) }, state.inputs.spStat.ordinal, { actions.onSpStat(Stat.entries[it]) }, Modifier.fillMaxWidth(),
                    contentDescriptions = Stat.entries.map(::statName),
                )
                SpSlider("SP", state.inputs.sp[state.inputs.spStat], actions::onSp, Modifier.heightIn(min = 48.dp), max = state.maxSpPerStat)
                // B10: the field names itself, "Nature".
                NatureField(state.inputs.picked ?: state.nature ?: Nature.SERIOUS, { natureOpen = true })
            }
        }
        AbilitiesTab(state.abilities, state.megaNotes, onOpenAbility)
    }
    if (natureOpen) PixelBottomSheet({ natureOpen = false }, title = "Nature") {
        NatureGrid(
            state.inputs.picked ?: state.nature ?: Nature.SERIOUS, { actions.onNature(it); natureOpen = false },
            Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        )
    }
}

/**
 * Spec 6.2 matchups, as page sections: "Damage taken" with a "?" ([matchupHelp]: the neutral count and [ABILITY_RULE_NOTE]:
 * abilities count only when every ability the species can have does it), the rows, then the counter finder's button.
 */
@Composable
internal fun MatchupsTab(groups: List<Pair<Double, List<String>>>, name: String, onOpenCounters: () -> Unit, attackers: MetaAttackers? = null, targets: MetaTargets? = null) {
    // B12: a multiplier no type hits for (often ×4 and ×0) takes no row; the "?" still counts every type.
    val shown = visibleMatchups(groups)
    // Measured outside the rows: every group shows symbols or none does (the chips get what the badge and word leave).
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)) {
        val symbols = groupsShowSymbols(shown.map { it.second }, maxWidth - MATCHUP_CHIPS_INSET)
        Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            Column {
                SectionLabel("Damage taken") { HelpButton(matchupHelp(groups, name), boxed = false) }
                if (shown.isEmpty()) Text("Every type hits $name for ×1.", Modifier.padding(vertical = 8.dp), style = MaterialTheme.pokiType.body)
                shown.forEach { (m, types) -> MatchupRow(m, types, symbols) } // each row ends in its own divider
            }
            // Item 21: who in the meta it hits hard (the default) or who hits it hard (usage ranks only), then the counter finder.
            if (attackers != null || targets != null) MetaMatchupSection(attackers, targets, name)
            PixelButton(
                "Find counters", onOpenCounters, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary,
                icon = appIconVector(IconMeaning.Counters), spokenText = "Open counter finder",
            )
            // A4: where the ranks come from, once, at the bottom of the tab.
            val credit = attackers?.let { Triple(it.label, it.source, it.url) } ?: targets?.let { Triple(it.label, it.source, it.url) }
            if (credit != null) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelDivider()
                SourceLine(credit.first, credit.second, credit.third)
            }
        }
    }
}

/** B12: the groups that have a type in them; an empty multiplier row says nothing the "?" doesn't. */
internal fun visibleMatchups(groups: List<Pair<Double, List<String>>>): List<Pair<Double, List<String>>> = groups.filter { it.second.isNotEmpty() }

/** Item 21: the two views of the meta section, "It hits" (the default: who this Pokémon hits hard) and "Hits it". */
internal val META_VIEWS = listOf("It hits", "Hits it")

/** Item 21: the view the meta section opens on: the meta Pokémon this one hits super-effectively. */
internal const val META_VIEW_IT_HITS = 0

/** Item 21: the section title follows the switch. */
internal fun metaSectionTitle(view: Int): String = if (view == META_VIEW_IT_HITS) "Top meta targets" else "Top meta attackers"

/** Item 21: "It hits" with no target in the top of the list; no button, the counter finder stays under the section. */
internal const val NO_META_TARGETS = "Doesn't hit any top meta Pokémon super-effectively"

/** Item 21: the "?" beside "Top meta targets": what counts, the ability rule and where the ranks come from. */
internal fun metaTargetsHelp(name: String, source: String): HelpTopic = HelpTopic(
    "Top meta targets",
    listOf(
        "Most used Pokémon that $name hits super-effectively with its own types and the attacking moves at least a quarter of its sets run. Its own types only when there are no set numbers.",
        "Each target's usual ability counts: no Ground into Levitate, Water into Water Absorb, Fire into Flash Fire and the like.",
        "Tap a row to see the moves that do it.",
        "Ranks: $source.",
    ),
)

/** Item 21: the "?" beside "Top meta attackers" (the line that used to sit open under the title) and where the ranks come from. */
internal fun metaAttackersHelp(name: String, source: String): HelpTopic = HelpTopic(
    "Top meta attackers",
    listOf("Most used Pokémon with a type of their own that hits $name super-effectively.", "Ranks: $source."),
)

/**
 * Item 21: the meta section under "Damage taken": the "It hits" | "Hits it" switch (the standard segmented control, ink fill and
 * notch), then the list it picks under a title that follows it, with its explanation behind the title's "?".
 */
@Composable
private fun MetaMatchupSection(attackers: MetaAttackers?, targets: MetaTargets?, name: String) {
    var view by rememberSaveable { mutableIntStateOf(META_VIEW_IT_HITS) }
    val itHits = view == META_VIEW_IT_HITS
    val source = (targets?.label ?: attackers?.label).orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        SegmentedControl(
            META_VIEWS, view, { view = it }, Modifier.fillMaxWidth(),
            contentDescriptions = listOf("Meta Pokémon $name hits super-effectively", "Meta Pokémon that hit $name super-effectively"),
        )
        Column {
            SectionLabel(metaSectionTitle(view)) { HelpButton(if (itHits) metaTargetsHelp(name, source) else metaAttackersHelp(name, source), boxed = false) }
            if (itHits) MetaTargetRows(targets?.list.orEmpty(), name) else MetaAttackerRows(attackers?.list.orEmpty())
        }
    }
}

/** Item 21 "It hits": rank, sprite, name and the types that hit for ×2 or more; a tap shows the moves behind them. Ranks only, never a share. */
@Composable
private fun MetaTargetRows(targets: List<MetaTarget>, name: String) {
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    if (targets.isEmpty()) Text(NO_META_TARGETS, Modifier.padding(vertical = 8.dp), style = t.body)
    targets.forEach { tg ->
        val moves = tg.hits.mapNotNull { it.move }
        var open by rememberSaveable(tg.id) { mutableStateOf(false) }
        val spoken = "${tg.name}, usage rank ${tg.rank}, $name hits it with " + tg.hits.joinToString(" and ") { h -> h.move?.let { "$it, ${h.type}" } ?: h.type }
        Column(
            Modifier.fillMaxWidth()
                .then(if (moves.isEmpty()) Modifier else Modifier.pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide the moves" else "Show the moves") { open = !open })
                .peekOnRow(tg.spriteId).clearAndSetSemantics { contentDescription = spoken },
        ) {
            MetaRankRow(tg.rank, tg.spriteId, tg.type, tg.name, tg.hits.map { it.type })
            if (open) OneLineText(
                "With ${moves.joinToString(", ")}", Modifier.fillMaxWidth().padding(start = META_NAME_INSET, bottom = 8.dp), style = t.caption, color = ink,
            )
        }
        PixelDivider()
    }
}

/** B12 "Hits it": rank, sprite, name and the types of its own that hit for ×2 or more. Ranks only, never a share. */
@Composable
private fun MetaAttackerRows(attackers: List<MetaAttacker>) {
    if (attackers.isEmpty()) Text("None of the most used Pokémon does.", Modifier.padding(vertical = 8.dp), style = MaterialTheme.pokiType.body)
    attackers.forEach { a ->
        MetaRankRow(
            a.rank, a.spriteId, a.type, a.name, a.hits,
            Modifier.peekOnRow(a.spriteId).clearAndSetSemantics { contentDescription = "${a.name}, usage rank ${a.rank}, hits with ${a.hits.joinToString(" and ")}" },
        )
        PixelDivider()
    }
}

/** One 48 dp meta row: "#4", the sprite, the name (one line, shrinks then ellipsis) and a type symbol per hit. */
@Composable
private fun MetaRankRow(rank: Int, spriteId: String, type: String, name: String, hits: List<String>, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("#$rank", Modifier.widthIn(min = 36.dp), style = t.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        SpriteSlot(spriteId, type, Sprites.inline, contentDescription = null)
        OneLineText(name, Modifier.weight(1f), style = t.body.copy(fontWeight = FontWeight.SemiBold))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { hits.forEach { TypeChip(it, size = ChipSize.Symbol) } }
    }
}

/** Where a meta row's name starts: the rank (36) and the sprite (40) with their 10 dp gaps. */
private val META_NAME_INSET = 96.dp

/** What the badge, the word and the gaps take from a matchup row's width: badge 40, word 52, two 12 dp gaps (the rows sit on the page, no card padding). */
private val MATCHUP_CHIPS_INSET = 116.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchupRow(m: Double, types: List<String>, symbols: Boolean) {
    val t = MaterialTheme.pokiType
    val step = MaterialTheme.scales.multiplier.getValue(m)
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val spoken = "${multiplierWord(m)}, ${multiplierSpoken(m)}: ${types.joinToString(", ").ifEmpty { "none" }}"
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 8.dp).clearAndSetSemantics { contentDescription = spoken },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                weaknessLabel(m).first, Modifier.widthIn(min = 40.dp).background(step.fill, PixelShapes.c2).padding(horizontal = 6.dp, vertical = 4.dp),
                style = t.label, color = step.ink, textAlign = TextAlign.Center,
            )
            Text(multiplierWord(m), Modifier.widthIn(min = 52.dp), style = t.body, color = ink)
            if (types.isEmpty()) Text("None", Modifier.weight(1f), style = t.body, color = ink)
            else FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                types.forEach { TypeChip(it, symbol = symbols) }
            }
        }
        PixelDivider()
    }
}
