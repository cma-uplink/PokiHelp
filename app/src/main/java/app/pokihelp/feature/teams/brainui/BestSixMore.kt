package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamPlan
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.teamRoster

private enum class RuleList { MUST, NEVER }

/** Must have (up to five), Never use and Required jobs; each change is kept at once. Pokémon lists show their sprites. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RulesCard(data: GameData, rules: BestSixRules, plan: TeamPlan, ownedIds: Set<String>, onChange: (BestSixRules) -> Unit) = SectionCard("Rules", icon = null) {
    var adding by rememberSaveable { mutableStateOf<RuleList?>(null) }
    val t = MaterialTheme.pokiType
    @Composable
    fun Group(title: String, ids: List<String>, list: RuleList, full: Boolean) {
        Text(title, Modifier.semantics { heading() }, style = t.cardTitle)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            ids.mapNotNull(data.speciesById::get).forEach { s ->
                PixelFilterChip(s.name, true, { onChange(rules.without(s.id)) }, leading = { SpriteSlot(s.spriteId, s.types.first(), 24.dp, contentDescription = null) })
            }
            if (!full) PixelButton("Add", { adding = list }, style = PixelButtonStyle.Secondary, icon = PixelIcons.plus, spokenText = "Add to $title")
        }
    }
    Text("Tap a Pokémon to take it off. Rules are kept for next time.", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Group("Must have", rules.must, RuleList.MUST, rules.must.size >= MAX_MUST)
    Group("Never use", rules.never.sorted(), RuleList.NEVER, false)
    Text("Required jobs", Modifier.semantics { heading() }, style = t.cardTitle)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        ruleJobs(plan).forEach { job -> PixelFilterChip(job.label, job in rules.jobs, { onChange(rules.toggled(job)) }) }
    }
    adding?.let { list ->
        val taken = rules.must + rules.never
        val roster = teamRoster(data).filter { it.id !in taken }.sortedWith(compareBy({ it.id !in ownedIds }, { it.name }))
        SpeciesPickerSheet(roster, onPick = { id -> onChange(if (list == RuleList.MUST) rules.withMust(id) else rules.withNever(id)); adding = null }, onDismiss = { adding = null })
    }
}

/** Pairs of yours that help each other, one line each; a tap builds around both. "One away" pairs name the half to get. */
@Composable
internal fun PairsCard(data: GameData, pairs: List<StrongPair>, onBuild: (StrongPair) -> Unit) {
    if (pairs.isEmpty()) return
    SectionCard("Strong pairs", icon = null) {
        Text("Pairs that help each other by rule. Tap one to build around it.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        pairs.forEach { p ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Build around this pair") { onBuild(p) },
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(p.a, p.b).mapNotNull(data.speciesById::get).forEach { SpriteSlot(it.spriteId, it.types.first(), 32.dp, contentDescription = null) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    p.missing?.let { m -> StatusTag("One away: get ${data.speciesById[m]?.name ?: m}", PixelIcons.info, StatusTone.NEUTRAL) }
                    Text(p.text, style = MaterialTheme.pokiType.body)
                }
            }
        }
    }
}

/** The result's teams side by side: tap one to see it in full below. */
@Composable
internal fun TeamChooser(data: GameData, teams: List<BestTeam>, picked: Int, onPick: (Int) -> Unit) {
    if (teams.size < 2) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cols = glanceColumns(maxWidth.value, LocalDensity.current.fontScale)
        val cards: @Composable (Modifier) -> Unit = { m -> teams.forEachIndexed { i, team -> Glance(i, glance(data, team), i == picked, m) { onPick(i) } } }
        if (cols == 3) Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { cards(Modifier.weight(1f)) }
        else Column(verticalArrangement = Arrangement.spacedBy(Rhythm.item)) { cards(Modifier.fillMaxWidth()) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Glance(index: Int, g: TeamGlance, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val words = "Team ${index + 1}${if (chosen) ", chosen" else ""}. Grade ${g.grade}. ${g.species.joinToString { it.name }}. " +
        (if (g.missing.isEmpty()) "No job missing. " else "Missing: ${g.missing.joinToString()}. ") + (if (g.weak.isEmpty()) "No weak spot." else "Weak to ${g.weak.joinToString()}.")
    PixelCard(modifier.semantics { selected = chosen }.clearAndSetSemantics { contentDescription = words; selected = chosen }, onClick = onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            if (chosen) StatusTag("Team ${index + 1}", PixelIcons.check, StatusTone.GOOD) else Text("Team ${index + 1}", style = t.cardTitle)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            g.species.forEach { SpriteSlot(it.spriteId, it.types.first(), 32.dp, contentDescription = null) }
        }
        Text("Grade ${g.grade}", style = t.body)
        Text(if (g.missing.isEmpty()) "Every job" else "Missing: ${g.missing.joinToString()}", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if (g.weak.isEmpty()) "No weak spot" else "Weak: ${g.weak.joinToString()}", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The not-owned Pokémon that would lift the chosen team, with "I have it". */
@Composable
internal fun NextCard(data: GameData, next: Load<List<NextPick>>, onHave: (String) -> Unit) {
    val list = (next as? Load.Ready)?.value
    if (list != null && list.isEmpty()) return
    SectionCard("What should I get next?", icon = null) {
        when {
            next is Load.Failed -> ReasonLine(Reason("next", UNAVAILABLE, tone = Tone.WARN))
            list == null -> SkeletonBlock(Modifier.fillMaxWidth().height(72.dp))
            else -> list.forEachIndexed { i, p ->
                val s: Species = data.speciesById[p.speciesId] ?: return@forEachIndexed
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    SpriteSlot(s.spriteId, s.types.first(), 40.dp, contentDescription = null)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(breakAfterHyphen(s.name) + if (i == 0) "" else " (runner-up)", style = MaterialTheme.pokiType.cardTitle)
                        Text(nextPickLine(p) { data.speciesById[it]?.name ?: it }, style = MaterialTheme.pokiType.body)
                    }
                    PixelButton("I have it", { onHave(p.speciesId) }, style = PixelButtonStyle.Secondary, spokenText = "I have ${s.name}: add it to My Pokémon")
                }
            }
        }
    }
}

/** What the rules could not keep, each with its smallest change. */
@Composable
internal fun RuleProblems(lines: List<String>) = lines.forEach { ReasonLine(Reason("rule", it, tone = Tone.WARN)) }
