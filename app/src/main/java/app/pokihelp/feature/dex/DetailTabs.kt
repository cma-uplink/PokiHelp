package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.RankedPokemonRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.feature.teams.NatureField
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.NatureGrid
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.multiplierSpoken
import app.pokihelp.core.designsystem.components.weaknessLabel
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.pro.SourceLine

/** "Weak", "Resists" or "Immune": the word beside a multiplier badge. */
internal fun multiplierWord(m: Double): String = weaknessLabel(m).second

/** B10: what the closed "Try a spread" row says it holds: nothing set yet, or the SP spent and the nature picked. */
internal fun spreadSummary(spent: Int, maxTotal: Int, nature: Nature?): String = when {
    spent == 0 && nature == null -> "SP and nature"
    else -> listOfNotNull(if (spent > 0) "$spent of $maxTotal SP" else null, nature?.displayName).joinToString(" · ")
}

/**
 * Stats tab: the stat table with its total, "Try a spread" (closed at first: the six stats in one line and the nature; the table above shows the result), the abilities
 * with the Mega's first, and the way to a team built around this Pokémon.
 */
@Composable
internal fun StatsTab(state: DetailUiState, actions: DetailActions, onBuildAround: (() -> Unit)? = null, startSpread: Boolean = false, goals: SpreadGoals? = null, onOpenAbility: (String) -> Unit) {
    var natureOpen by rememberSaveable { mutableStateOf(false) }
    var spreadOpen by rememberSaveable { mutableStateOf(startSpread) }
    val nature = state.inputs.picked ?: state.nature
    Column(Modifier.fillMaxWidth().padding(start = detailPad(), end = detailPad(), top = if (LocalWideDetail.current) Spacing.lg else 12.dp)) {
        if (state.species.isUpcoming) NotInChampionsNote(modifier = Modifier.padding(bottom = Spacing.sm))
        battleFormNote(state.species)?.let { Text(it, Modifier.padding(bottom = Spacing.sm), style = MaterialTheme.pokiType.body) }
        StatBlock(state.stats, state.bst, Modifier.tourSpot(TourSpot.PokemonStats), spread = spreadOpen || state.inputs.sp.total > 0 || nature != null)
        PixelDivider()
        Column(Modifier.tourSpot(TourSpot.PokemonSpread)) {
            LeadRow("Try a spread", { spreadOpen = !spreadOpen }, value = if (spreadOpen) null else spreadSummary(state.maxSpTotal - state.spLeft, state.maxSpTotal, nature), open = spreadOpen)
            if (spreadOpen) {
                SpTiles(state.inputs.sp, state.maxSpPerStat, state.maxSpTotal, actions::onSp)
                NatureField(nature ?: Nature.SERIOUS, { natureOpen = true }, Modifier.padding(top = 8.dp, bottom = 12.dp))
                goals?.let { SpreadGoalsRows(it) }
            }
        }
        PixelDivider()
        Column(Modifier.tourSpot(TourSpot.PokemonAbility)) { AbilityRows(state.abilities, state.megaNotes, onOpenAbility) }
        if (onBuildAround != null) LeadRow(
            "Build a team around it", onBuildAround, spoken = "Build a team around ${state.name}", leading = { AppIcon(IconMeaning.BestSix, null, size = Dense.glyph) },
        )
    }
    if (natureOpen) PickerDialog("Nature", { natureOpen = false }) {
        NatureGrid(nature ?: Nature.SERIOUS, { actions.onNature(it); natureOpen = false }, Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp))
    }
}

/**
 * Matchups tab: how hard each type hits it ("Damage taken", its "?" is [matchupHelp]: the neutral count and [ABILITY_RULE_NOTE]:
 * abilities count only when every ability the species can have does it), the meta Pokémon it beats or fears, and the counter finder.
 */
@Composable
internal fun MatchupsTab(
    groups: List<Pair<Double, List<String>>>, name: String, onOpenCounters: () -> Unit, attackers: MetaAttackers? = null, targets: MetaTargets? = null,
    host: MatchupSheetHost? = null, // a row opens its matchup sheet; null: rows only show (previews)
) = Column(Modifier.fillMaxWidth().padding(start = detailPad(), end = detailPad(), top = 12.dp)) {
    // B12: a multiplier no type hits for (often ×4 and ×0) takes no row; the "?" still counts every type.
    val shown = visibleMatchups(groups)
    SectionLabel("Damage taken") { HelpButton(matchupHelp(groups, name), boxed = false) }
    if (shown.isEmpty()) Text("Every type hits $name for ×1.", Modifier.padding(vertical = 8.dp), style = MaterialTheme.pokiType.body)
    shown.forEach { (m, types) -> MatchupRow(m, types) } // each row ends in its own divider
    // Item 21: the meta Pokémon it is strong against (the default) or threatened by (usage ranks only), then the counter finder.
    if (attackers != null || targets != null) MetaMatchupSection(attackers, targets, name, host)
    PixelButton(
        "Find counters", onOpenCounters, Modifier.fillMaxWidth().padding(top = 8.dp), style = PixelButtonStyle.Secondary,
        icon = appIconVector(IconMeaning.Counters), spokenText = "Open counter finder",
    )
    // A4: where the ranks come from, once, at the bottom of the tab.
    val credit = attackers?.let { Triple(it.label, it.source, it.url) } ?: targets?.let { Triple(it.label, it.source, it.url) }
    if (credit != null) SourceLine(credit.first, credit.second, credit.third, Modifier.padding(top = 16.dp))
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
internal fun noMetaAttackers(name: String): String = "No top meta Pokémon is super effective against $name"

/** Item 21: the "?" in the "Strong against" view: what counts, the ability rule and where the ranks come from. */
internal fun metaTargetsHelp(name: String, source: String): HelpTopic = HelpTopic(
    "Strong against",
    listOf(
        "The most used Pokémon that $name is super effective against, in usage rank order, from the top $META_ROWS_TOP.",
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
        "The most used Pokémon with a type of their own, or a move in at least a quarter of their sets, that is super effective against $name, in usage rank order, from the top $META_ROWS_TOP.",
        "Tap a row for the matchup in detail: the damage, the KO, the reply and who moves first.",
        "Ranks: $source.",
    ),
)

/** Item 21: what TalkBack reads for a "Strong against" row: "Rillaboom, usage rank 1, Charizard is super effective with Heat Wave (Fire) and Flying". */
internal fun metaTargetSpoken(t: MetaTarget, name: String): String =
    "${t.name}, usage rank ${t.rank}, $name is super effective with " + t.hits.joinToString(" and ") { h -> h.move?.let { "$it (${h.type})" } ?: h.type }

/** Item 21: what TalkBack reads for a "Threatened by" row: "Primarina, usage rank 5, super effective on Charizard with Water". */
internal fun metaAttackerSpoken(a: MetaAttacker, name: String): String =
    "${a.name}, usage rank ${a.rank}, super effective on $name with ${a.hits.joinToString(" and ") { h -> h.move?.let { "$it (${h.type})" } ?: h.type }}"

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
    SegmentedControl(
        META_VIEWS, view, { view = it }, Modifier.fillMaxWidth().padding(top = 12.dp),
        contentDescriptions = listOf("Top meta Pokémon $name is strong against", "Top meta Pokémon $name is threatened by"),
    )
    SectionLabel(META_SECTION_TITLE, Modifier.padding(top = 16.dp)) { HelpButton(if (strong) metaTargetsHelp(name, source) else metaAttackersHelp(name, source), boxed = false) }
    if (strong) MetaTargetRows(targets?.list.orEmpty(), name, open) else MetaAttackerRows(attackers?.list.orEmpty(), name, open)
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
    MetaView.THREATENED_BY -> attackers?.list?.firstOrNull { it.id == id }?.hits.orEmpty()
}

/** Item 21 "Strong against": a tap opens the matchup sheet ([onOpen]). Ranks only, never a share. */
@Composable
private fun MetaTargetRows(targets: List<MetaTarget>, name: String, onOpen: ((String) -> Unit)?) {
    if (targets.isEmpty()) Text(NO_META_TARGETS, Modifier.padding(vertical = 8.dp), style = MaterialTheme.pokiType.body)
    targets.forEach { MetaRow(it.id, it.rank, it.name, it.spriteId, it.type, it.best, metaTargetSpoken(it, name), onOpen) }
}

/** B12 "Threatened by": the same row, with the foe's best hit on this Pokémon. */
@Composable
private fun MetaAttackerRows(attackers: List<MetaAttacker>, name: String, onOpen: ((String) -> Unit)?) {
    if (attackers.isEmpty()) Text(noMetaAttackers(name), Modifier.padding(vertical = 8.dp), style = MaterialTheme.pokiType.body)
    attackers.forEach { MetaRow(it.id, it.rank, it.name, it.spriteId, it.type, it.best, metaAttackerSpoken(it, name), onOpen) }
}

/** What TalkBack says a meta row's tap does. */
internal const val META_ROW_ACTION = "Show the matchup in detail"

/** One meta row: rank, sprite, name over the best hit with its type, and the multiplier; a long press peeks. */
@Composable
private fun MetaRow(id: String, rank: Int, name: String, spriteId: String, type: String, best: BestHit?, spoken: String, onOpen: ((String) -> Unit)?) {
    RankedPokemonRow(
        rank, name, emptyList(), spriteId, spoken, { onOpen?.invoke(id) }, frameType = type,
        caption = best?.let { it.hit.move ?: "${it.hit.type} type" }, captionType = best?.hit?.type, clickLabel = META_ROW_ACTION,
        value = best?.let { { Text("×" + decimalText(it.factor), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, softWrap = false) } },
    )
    PixelDivider()
}

/** "2", "4", "1.5". */
internal fun decimalText(v: Double): String = v.toBigDecimal().stripTrailingZeros().toPlainString()

/** One multiplier: its badge (▲ takes more, ✓ takes less) and the types that hit for it. Not a button, so 40dp. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchupRow(m: Double, types: List<String>) {
    val times = weaknessLabel(m).first
    val word = multiplierWord(m)
    val spoken = "$word, ${multiplierSpoken(m)}: ${types.joinToString(", ")}"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(top = 7.dp, bottom = 8.dp).clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatusBadge("$times $word", if (m > 1) StatusTone.BAD else StatusTone.GOOD, Modifier.widthIn(min = 100.dp))
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { types.forEach { TypeChip(it) } }
    }
    PixelDivider()
}
