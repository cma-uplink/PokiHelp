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
internal fun MatchupsTab(
    groups: List<Pair<Double, List<String>>>, name: String, onOpenCounters: () -> Unit, attackers: MetaAttackers? = null, targets: MetaTargets? = null,
    host: MatchupSheetHost? = null, // a row opens its matchup sheet; null: rows only show (previews)
) {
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
            // Item 21: the meta Pokémon it is strong against (the default) or threatened by (usage ranks only), then the counter finder.
            if (attackers != null || targets != null) MetaMatchupSection(attackers, targets, name, host)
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

/** Item 21: the two views of the meta section, "Strong against" (the default: who this Pokémon is super effective against) and "Threatened by". */
internal val META_VIEWS = listOf("Strong against", "Threatened by")

/** Item 21: the view the meta section opens on: the meta Pokémon this one is super effective against. */
internal const val META_VIEW_STRONG_AGAINST = 0

/** Item 21: one title for both views ("TOP META POKÉMON" in caps); the switch says which list it is. */
internal const val META_SECTION_TITLE = "Top meta Pokémon"

/** Item 21: "Strong against" with no target in the top of the list; no button, the counter finder stays under the section. */
internal const val NO_META_TARGETS = "Not super effective against any top meta Pokémon"

/** Item 21: "Threatened by" with no attacker in the top of the list. */
internal fun noMetaAttackers(name: String): String = "No top meta Pokémon has a type that is super effective against $name"

/** Item 21: the "?" in the "Strong against" view: what counts, the ability rule and where the ranks come from. */
internal fun metaTargetsHelp(name: String, source: String): HelpTopic = HelpTopic(
    "Strong against",
    listOf(
        "The most used Pokémon that $name is super effective against, in usage rank order.",
        "It counts $name's own types and the attacking moves in at least a quarter of its sets. Without set data, only its own types count.",
        "Each target's usual ability is respected: a Ground move doesn't count against Levitate, nor Water against Water Absorb or Fire against Flash Fire.",
        "Tap a row for the matchup in detail: the damage, the KO, the reply and who moves first.",
        "Ranks: $source.",
    ),
)

/** Item 21: the "?" in the "Threatened by" view and where the ranks come from. */
internal fun metaAttackersHelp(name: String, source: String): HelpTopic = HelpTopic(
    "Threatened by",
    listOf(
        "The most used Pokémon with a type of their own that is super effective against $name, in usage rank order.",
        "Tap a row for the matchup in detail: the damage, the KO, the reply and who moves first.",
        "Ranks: $source.",
    ),
)

/** Item 21: what TalkBack reads for a "Strong against" row: "Rillaboom, usage rank 1, Charizard is super effective with Heat Wave (Fire) and Flying". */
internal fun metaTargetSpoken(t: MetaTarget, name: String): String =
    "${t.name}, usage rank ${t.rank}, $name is super effective with " + t.hits.joinToString(" and ") { h -> h.move?.let { "$it (${h.type})" } ?: h.type }

/** Item 21: what TalkBack reads for a "Threatened by" row: "Primarina, usage rank 5, super effective on Charizard with Water". */
internal fun metaAttackerSpoken(a: MetaAttacker, name: String): String =
    "${a.name}, usage rank ${a.rank}, super effective on $name with ${a.hits.joinToString(" and ")}"

/**
 * Item 21: the meta section under "Damage taken": the "Strong against" | "Threatened by" switch (the standard segmented control,
 * ink fill and notch), then the list it picks under "Top meta Pokémon", with its explanation behind the title's "?".
 */
@Composable
private fun MetaMatchupSection(attackers: MetaAttackers?, targets: MetaTargets?, name: String, host: MatchupSheetHost?) {
    var view by rememberSaveable { mutableIntStateOf(META_VIEW_STRONG_AGAINST) }
    // The row whose matchup sheet is open, in the view it was opened from; kept through rotation.
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var openView by rememberSaveable { mutableIntStateOf(META_VIEW_STRONG_AGAINST) }
    val strong = view == META_VIEW_STRONG_AGAINST
    val source = (targets?.label ?: attackers?.label).orEmpty()
    val open: ((String) -> Unit)? = host?.let { { id -> openId = id; openView = view } }
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        SegmentedControl(
            META_VIEWS, view, { view = it }, Modifier.fillMaxWidth(),
            contentDescriptions = listOf("Top meta Pokémon $name is strong against", "Top meta Pokémon $name is threatened by"),
        )
        Column {
            SectionLabel(META_SECTION_TITLE) { HelpButton(if (strong) metaTargetsHelp(name, source) else metaAttackersHelp(name, source), boxed = false) }
            if (strong) MetaTargetRows(targets?.list.orEmpty(), name, open) else MetaAttackerRows(attackers?.list.orEmpty(), name, open)
        }
    }
    val id = openId
    val other = id?.let { host?.data?.speciesById?.get(it) }
    if (host != null && other != null) {
        val metaView = if (openView == META_VIEW_STRONG_AGAINST) MetaView.STRONG_AGAINST else MetaView.THREATENED_BY
        val qualifying = metaRowHits(metaView, id, targets, attackers)
        MatchupDetailSheet(host, other, metaView, qualifying) { openId = null }
    }
}

/** The super-effective hits that put row [id] in [view]'s list: the moves behind them for "Strong against", the types for "Threatened by". */
internal fun metaRowHits(view: MetaView, id: String, targets: MetaTargets?, attackers: MetaAttackers?): List<MetaHit> = when (view) {
    MetaView.STRONG_AGAINST -> targets?.list?.firstOrNull { it.id == id }?.hits.orEmpty()
    MetaView.THREATENED_BY -> attackers?.list?.firstOrNull { it.id == id }?.hits.orEmpty().map { MetaHit(it) }
}

/** Item 21 "Strong against": rank, sprite, name and the types that are super effective; a tap opens the matchup sheet ([onOpen]). Ranks only, never a share. */
@Composable
private fun MetaTargetRows(targets: List<MetaTarget>, name: String, onOpen: ((String) -> Unit)?) {
    if (targets.isEmpty()) Text(NO_META_TARGETS, Modifier.padding(vertical = 8.dp), style = MaterialTheme.pokiType.body)
    targets.forEach { tg ->
        MetaRankRow(tg.rank, tg.spriteId, tg.type, tg.name, tg.hits.map { it.type }, Modifier.metaRow(tg.id, tg.spriteId, metaTargetSpoken(tg, name), onOpen))
        PixelDivider()
    }
}

/** B12 "Threatened by": rank, sprite, name and the types of its own that are super effective; a tap opens the matchup sheet. Ranks only, never a share. */
@Composable
private fun MetaAttackerRows(attackers: List<MetaAttacker>, name: String, onOpen: ((String) -> Unit)?) {
    if (attackers.isEmpty()) Text(noMetaAttackers(name), Modifier.padding(vertical = 8.dp), style = MaterialTheme.pokiType.body)
    attackers.forEach { a ->
        MetaRankRow(a.rank, a.spriteId, a.type, a.name, a.hits, Modifier.metaRow(a.id, a.spriteId, metaAttackerSpoken(a, name), onOpen))
        PixelDivider()
    }
}

/** A meta row: a tap opens its matchup sheet (when [onOpen] is given), a long press peeks, and TalkBack reads [spoken]. */
@Composable
private fun Modifier.metaRow(id: String, spriteId: String, spoken: String, onOpen: ((String) -> Unit)?): Modifier =
    (if (onOpen == null) this else this.pixelClickable(role = Role.Button, onClickLabel = META_ROW_ACTION) { onOpen(id) })
        .peekOnRow(spriteId).clearAndSetSemantics { contentDescription = spoken }

/** What TalkBack says a meta row's tap does. */
internal const val META_ROW_ACTION = "Show the matchup in detail"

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
            // Not a button (read only), so no 48 dp target: 40 dp keeps one row of chips clear of the dividers (owner rule, no wasted space).
            Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 6.dp).clearAndSetSemantics { contentDescription = spoken },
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
