package app.pokihelp.feature.dex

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

/** "Weak", "Resists" or "Immune": the word beside a multiplier badge. */
internal fun multiplierWord(m: Double): String = weaknessLabel(m).second

/**
 * Stats tab: level-50 values with bars, base column and the total, then the team slot editor's sections, each under a divider:
 * Stat Points (the SP spent and a "?" in the label, the stat picker, the slider, the nature field) and the abilities (D9).
 */
@Composable
internal fun StatsTab(state: DetailUiState, actions: DetailActions, onBuildAround: (() -> Unit)? = null, onOpenAbility: (String) -> Unit) {
    var natureOpen by rememberSaveable { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        // Build around (2026-12-25): the tab's first item, since the header's four icons leave no room for a fifth at 360 dp.
        if (onBuildAround != null) PixelButton(
            "Build a team around it", onBuildAround, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.teams,
            maxLines = 1, shorter = listOf("Build around it"), spokenText = "Build a team around ${state.name}",
        )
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
        PixelDivider()
        // The editor's Stat Points section: the stat block above already shows each stat's SP part and its new value.
        Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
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
            NatureField(state.inputs.picked ?: state.nature ?: Nature.SERIOUS, { natureOpen = true }, bare = true)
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
internal fun MatchupsTab(groups: List<Pair<Double, List<String>>>, name: String, onOpenCounters: () -> Unit) {
    // Measured outside the rows: every group shows symbols or none does (the chips get what the badge and word leave).
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
        val symbols = groupsShowSymbols(groups.map { it.second }, maxWidth - MATCHUP_CHIPS_INSET)
        Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            Column {
                SectionLabel("Damage taken") { HelpButton(matchupHelp(groups, name), boxed = false) }
                groups.forEach { (m, types) -> MatchupRow(m, types, symbols) } // each row ends in its own divider
            }
            PixelButton(
                "Find counters", onOpenCounters, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary,
                icon = appIconVector(IconMeaning.Counters), spokenText = "Open counter finder",
            )
        }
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
