package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.meta.metaThreatsLine
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.PlanJob
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.feature.collection.addOwned
import app.pokihelp.core.domain.brain.TeamPlan
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.teams.ActionSheet
import app.pokihelp.feature.teams.SheetAction
import app.pokihelp.feature.teams.teamRoster
import app.pokihelp.ui.LocalAppContainer
import java.util.Locale
import kotlin.math.roundToInt

/** H10, route BEST_SIX: first "Best 6 for what?", then the strongest team for that plan from the Pokémon you have, and why (spec 8.5, Best 6 plans spec). */
@Composable
fun BestSixScreen(data: GameData, onOpenTeam: (String) -> Unit, onOpenCollection: () -> Unit) {
    val container = LocalAppContainer.current
    val vm: BestSixViewModel = viewModel(
        key = "bestsix-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                BestSixViewModel(
                    container.brainHub.brains(data), container.collection.state, container.teams, container.preferences.bestSixPlan, container.preferences::setBestSixPlan,
                    savedRules = container.preferences.bestSixRules, keepRules = container.preferences::setBestSixRules, data = data,
                    addOwned = { id -> data.speciesById[id]?.let { s -> container.collection.update { addOwned(it, ownedKey(s), System.currentTimeMillis()) } } ?: false },
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val owned by vm.ownedCount.collectAsStateWithLifecycle()
    val ownedOnly by vm.ownedOnly.collectAsStateWithLifecycle()
    val saveFailed by vm.saveFailed.collectAsStateWithLifecycle()
    val choice by vm.choice.collectAsStateWithLifecycle()
    val readiness by vm.readiness.collectAsStateWithLifecycle()
    val ownedIds by vm.ownedIds.collectAsStateWithLifecycle()
    val rules by vm.rules.collectAsStateWithLifecycle()
    val pairs by vm.pairs.collectAsStateWithLifecycle()
    val picked by vm.picked.collectAsStateWithLifecycle()
    val next by vm.next.collectAsStateWithLifecycle()
    var message by remember { mutableStateOf<String?>(null) }
    var picking by rememberSaveable { mutableStateOf<PickMode?>(null) }
    var choosingStar by rememberSaveable { mutableStateOf(false) }
    var rebuilding by rememberSaveable { mutableStateOf(false) }
    val nameOf = { id: String -> data.speciesById[id]?.name ?: id }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = screenPadding()).padding(top = Spacing.md, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Rhythm.block),
        ) {
            val s = state
            if (s is BestSixState.Done) {
                val teams = teamsOf(s.team)
                TeamChooser(data, teams, picked, vm::pick)
                Result(teams.getOrNull(picked) ?: s.team, data, saveFailed, onChangePlan = vm::changePlan, onSave = { vm.save(nameOf, onOpenTeam) }, onRebuild = { rebuilding = true }, nameOf = nameOf,
                    problems = ruleProblems(rules, teams.getOrNull(picked) ?: s.team, ownedOnly, nameOf))
                message?.let { ReasonLine(Reason("owned", it)) }
                NextCard(data, next) { id -> vm.markOwned(id) { ok -> message = if (ok) "${nameOf(id)} is in My Pokémon now. Build again to use it." else "Couldn't add ${nameOf(id)}. Try again." } }
            } else {
            PlanHeader()
            OwnedOnlyRow(ownedOnly, vm::setOwnedOnly)
            val count = owned
            when {
                count == 0 -> EmptyState(BittoPose.Searching, "No Pokémon yet", "Mark the Pokémon you have first.") {
                    PixelButton("Open My Pokémon", onOpenCollection, style = PixelButtonStyle.Secondary)
                }
                count != null && count < 6 && ownedOnly -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ReasonLine(Reason("few", "You have $count Pokémon. The rest are filled from all Pokémon and marked Not owned."))
                    PixelButton("Open My Pokémon", onOpenCollection, style = PixelButtonStyle.Secondary)
                }
            }
            when (s) {
                is BestSixState.Running -> Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelProgressBar(s.progress)
                    Text("Checking teams… ${(s.progress * 100).roundToInt()}%", style = MaterialTheme.pokiType.body)
                    PixelButton("Cancel", vm::cancel, style = PixelButtonStyle.Secondary, icon = PixelIcons.cross)
                }
                else -> {
                    PlanGrid(choice.plan, readiness, { vm.choose(it) })
                    if (choice.plan == TeamPlan.AROUND) StarRow(choice.around?.let(nameOf)) { choosingStar = true }
                    RulesCard(data, rules, choice.plan, ownedIds, vm::setRules)
                    PairsCard(data, pairs, vm::buildAround)
                    if (s is BestSixState.Failed) BrainUnavailable()
                }
            }
            }
        }
        // Always in reach under the plans, so the default takes one tap. Owned-only with nothing owned still builds: the whole
        // team comes from all Pokémon, tagged Not owned.
        if (state is BestSixState.Idle || state is BestSixState.Failed) PixelButton(
            "Build my team", vm::build, Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().padding(horizontal = screenPadding(), vertical = Spacing.sm),
            enabled = choice.ready, icon = PixelIcons.sparkle,
        )
    }
    if (choosingStar) {
        val roster = remember(data, ownedIds) { teamRoster(data).sortedWith(compareBy({ it.id !in ownedIds }, { it.name })) }
        SpeciesPickerSheet(roster, onPick = { vm.choose(TeamPlan.AROUND, it); choosingStar = false }, onDismiss = { choosingStar = false })
    }
    if (rebuilding) ActionSheet(
        "Rebuild",
        listOf(
            SheetAction("Try again without…", PixelIcons.cross, "Leave some of these six out") { picking = PickMode.WITHOUT },
            SheetAction("Keep and rebuild", PixelIcons.check, "Keep some and build the rest around them") { picking = PickMode.KEEP },
        ),
    ) { rebuilding = false }
    val done = (state as? BestSixState.Done)?.team
    val mode = picking
    if (mode != null && done != null) MemberPickSheet(mode, done, data, onDismiss = { picking = null }) { ids ->
        picking = null
        if (mode == PickMode.WITHOUT) vm.rebuildWithout(ids) else vm.rebuildKeeping(ids)
    }
}

private enum class PickMode { WITHOUT, KEEP }

@Composable
private fun OwnedOnlyRow(checked: Boolean, onChange: (Boolean) -> Unit) = PixelCard {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Only my Pokémon", style = MaterialTheme.pokiType.cardTitle)
            Text("Off lets all Pokémon in.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelSwitch(checked, null)
    }
}

/** "Around a Pokémon": who it is built around, and the button that picks it. */
@Composable
private fun StarRow(name: String?, onChoose: () -> Unit) =
    ActionRow(if (name == null) "Choose" else "Change", onChoose, spokenButton = if (name == null) "Choose a Pokémon" else "Change $name") {
        Text(if (name == null) "Pick the Pokémon to build around." else "Built around $name", style = MaterialTheme.pokiType.body)
    }

@Composable
private fun Result(
    team: BestTeam, data: GameData, saveFailed: Boolean, onChangePlan: () -> Unit, onSave: () -> Unit, onRebuild: () -> Unit, nameOf: (String) -> String,
    problems: List<String> = emptyList(),
) {
    val report = team.plan
    val star = team.members.firstOrNull { report?.jobs?.getOrNull(it.slotIndex) == PlanJob.CHOSEN }?.candidate?.speciesId
    ActionRow("Change plan", onChangePlan, stackUnder = WIDE_ACTION_ROW) {
        Text(planHeading(report?.plan ?: TeamPlan.OVERALL, star?.let(nameOf)), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
    }
    report?.notice?.let { ReasonLine(Reason("notice", it, tone = Tone.WARN)) }
    RuleProblems(problems)
    val members = team.members.sortedBy { it.slotIndex }
    SixCard(members.mapNotNull { m -> data.speciesById[m.candidate.speciesId]?.let { it to report?.jobs?.getOrNull(m.slotIndex) } })
    SectionCard("Why these six", Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        if (report != null && report.plan != TeamPlan.OVERALL) PlanFitLine(report) else ReasonList(overallWhy(team.score))
        GradeBlock(gradeView(team.score), partHighlights(team.score))
        if (team.notOwnedCount > 0) ReasonLine(Reason("notowned", "${team.notOwnedCount} of 6 are not owned."))
        if (team.timedOut) ReasonLine(Reason("timeout", "Timed out: best found in ${seconds(BEST_SIX_BUDGET_MS)} s"))
        if (LocalMetaSource.current.isSample) SampleTag()
        ReasonLine(Reason("evaluated", "Matchups are one-on-one estimates, not full 2v2 battles. ${metaThreatsLine(LocalMetaSource.current)}."))
    }
    report?.let { JobCard(it.checklist) }
    SectionHeader("What each one does", Modifier.padding(top = Rhythm.section - Rhythm.block))
    if (LocalWidthClass.current == WidthClass.Expanded) {
        members.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                pair.forEach { MemberCard(it, team, data, report?.jobs?.getOrNull(it.slotIndex), Modifier.weight(1f)) }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    } else members.forEach { MemberCard(it, team, data, report?.jobs?.getOrNull(it.slotIndex)) }
    report?.let { PlanSections(it, nameOf) }
    if (saveFailed) ReasonLine(Reason("savefail", "Couldn't save the team. Try again."))
    PixelButton("Open as new team", onSave, Modifier.fillMaxWidth(), icon = PixelIcons.plus)
    PixelButton("Rebuild…", onRebuild, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, spokenText = "Rebuild: try again without some, or keep some")
}

/** The default budget from [BestSixOptions]. */
private val BEST_SIX_BUDGET_MS = BestSixOptions().budgetMs

private fun seconds(ms: Long) = String.format(Locale.ROOT, "%.1f", ms / 1000.0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberCard(pick: MemberPick, team: BestTeam, data: GameData, job: PlanJob?, modifier: Modifier = Modifier) {
    val slot = team.slots.getOrNull(pick.slotIndex) ?: pick.candidate.slot
    val species = slot.speciesId?.let(data.speciesById::get) ?: return
    val t = MaterialTheme.pokiType
    PixelCard(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(species.spriteId, species.types.first(), 48.dp, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(breakAfterHyphen(species.name), Modifier.realName(species.name), style = t.cardTitle)
                    job?.let { JobTag(it) }
                    if (!pick.candidate.owned) NotOwnedTag()
                }
                pick.candidate.buildLabel?.let { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        Text(buildSummary(slot, data), style = t.body)
        ReasonList(pick.reasons, max = 3)
    }
}

/** Multi-select of the six: leave them out ("Try again without…") or keep them ("Keep and rebuild"). */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun MemberPickSheet(mode: PickMode, team: BestTeam, data: GameData, onDismiss: () -> Unit, onBuild: (Set<String>) -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val ids = remember(team) { team.slots.mapNotNull { it.speciesId } }
    PixelBottomSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(if (mode == PickMode.WITHOUT) "Try again without…" else "Keep and rebuild", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            Text(
                if (mode == PickMode.WITHOUT) "Pick the Pokémon to leave out." else "Pick the Pokémon to keep. The rest are built around them.",
                style = MaterialTheme.pokiType.body,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ids.forEach { id ->
                    val on = id in chosen
                    PixelFilterChip(data.speciesById[id]?.name ?: id, on, { chosen = if (on) chosen - id else chosen + id })
                }
            }
            PixelButton("Build again", { onBuild(chosen.toSet()) }, Modifier.fillMaxWidth(), enabled = chosen.isNotEmpty(), icon = PixelIcons.sparkle)
        }
    }
}
