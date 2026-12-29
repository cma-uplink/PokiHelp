package app.pokihelp.feature.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GuidedBuild
import app.pokihelp.core.domain.brain.GuidedLane
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.TeamSearch
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.BuilderCheck
import app.pokihelp.core.domain.builder.BuilderChoice
import app.pokihelp.core.domain.builder.BuilderPick
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderResult
import app.pokihelp.core.domain.builder.HelpKind
import app.pokihelp.core.domain.builder.OwnFit
import app.pokihelp.core.domain.builder.OwnVerdict
import app.pokihelp.core.domain.builder.TeamBuilder
import app.pokihelp.core.domain.builder.builderFinish
import app.pokihelp.core.domain.builder.builderStep
import app.pokihelp.core.domain.builder.mainPlace
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.EngineLinkRow
import app.pokihelp.feature.teams.brainui.MarkedLine

/*
 * STAND-IN, deleted when the builder's parts are joined (plan, Task 6): the choice cards belong to Task 3 and the choice itself to Task 2. It
 * keeps their signatures so that the steps can be built, run and tested on their own.
 */

enum class NotForMe { DISLIKE, NOT_OWNED, WRONG_STYLE }

@Composable
fun ChoiceCards(choice: BuilderChoice, data: GameData, onAdd: (BuilderPick) -> Unit, onNotForMe: (BuilderPick, NotForMe) -> Unit, onOwn: () -> Unit) = Column {
    SectionLabel(choice.title)
    choice.alreadyFine?.let { MarkedLine(it, StatusTone.GOOD) }
    choice.best?.let { SectionLabel("Best pick"); StandInCard(it, data, onAdd, onNotForMe) }
    var all by rememberSaveable(choice.title) { mutableStateOf(false) }
    if (choice.alsoGood.isNotEmpty()) SectionLabel("Also good", Modifier.padding(top = 8.dp))
    (if (all) choice.alsoGood else choice.alsoGood.take(BuilderChoice.SHOWN)).forEach { StandInCard(it, data, onAdd, onNotForMe) }
    if (!all && choice.alsoGood.size > BuilderChoice.SHOWN) EngineLinkRow("Show more", null, { all = true }, open = false)
    choice.shortBecause?.let { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    EngineLinkRow("Choose my own Pokémon", null, onOwn)
}

@Composable
private fun StandInCard(p: BuilderPick, data: GameData, onAdd: (BuilderPick) -> Unit, onNotForMe: (BuilderPick, NotForMe) -> Unit) = Column(Modifier.padding(vertical = 6.dp)) {
    val form = battleSpecies(data, p.set) ?: return@Column
    val name = displayName(form)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SpriteSlot(form.spriteId, form.types.first(), Sprites.row, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.pokiType.cardTitle)
            Text(p.kind.label, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    p.good.forEach { MarkedLine(it.text, StatusTone.GOOD) }
    p.catches.forEach { MarkedLine(it.text, StatusTone.WARN) }
    p.betterWhen?.let { Text("Better when $it", style = MaterialTheme.pokiType.caption) }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelButton("Add", { onAdd(p) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Add $name", maxLines = 1)
        PixelButton("Not for me", { onNotForMe(p, NotForMe.DISLIKE) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "$name is not for me", maxLines = 1)
    }
    PixelDivider()
}

/** The real steps and finish with a plain choice behind them. */
internal class StandInBuilder(private val brain: DefaultTeamBrain) : TeamBuilder {
    override fun step(request: BuilderRequest, step: BuildStep, cancel: () -> Unit) = builderStep(brain, request, step, ::choose, cancel)
    override fun finish(request: BuilderRequest, cancel: () -> Unit, onProgress: (BuilderProgress) -> Unit) = builderFinish(brain, request, cancel, onProgress)
    override fun scoreOf(slots: List<TeamSlot>, changes: List<Change>, cancel: () -> Unit): TeamScore = brain.score(applyChanges(slots, changes), cancel)
    override fun check(request: BuilderRequest) = BuilderCheck()
    override fun improve(request: BuilderRequest, cancel: () -> Unit, onProgress: (BuilderProgress) -> Unit): BuilderResult = throw UnsupportedOperationException("Improving a team is not part of the steps")

    override fun choose(request: BuilderRequest, place: Int?, cancel: () -> Unit): BuilderChoice {
        val slots = request.slots
        val at = place ?: slots.indexOfFirst { it.speciesId == null }
        val main = mainPlace(brain, slots, request.main) ?: return BuilderChoice("", null, emptyList())
        val order = listOf(slots[main]) + slots.filterIndexed { i, s -> i != main && s.speciesId != null }
        val type = (request.problem as? BuilderProblem.Type)?.type
        val lanes = if (type != null) listOf(GuidedLane.SWITCH_IN to HelpKind.SAFE, GuidedLane.PULL_AWAY to HelpKind.BLOCKS) else listOf(GuidedLane.FILL to HelpKind.FILLS)
        val picks = lanes.flatMap { (lane, kind) ->
            GuidedBuild(brain).picks(order + List(TEAM_SIZE - order.size) { TeamSlot() }, lane, 6, checkCancel = cancel).map { p ->
                val s = p.candidate.slot
                BuilderPick(p.candidate.speciesId, at, s, kind, p.reasons.filter { it.tone == Tone.GOOD }, p.reasons.filter { it.tone != Tone.GOOD }, p.gain, slots.toMutableList().also { it[at] = s }, p.candidate.owned)
            }
        }.distinctBy { it.speciesId }.filter { it.speciesId !in request.exclude }
        val name = displayName(battleSpecies(brain.data, slots[main])!!)
        return BuilderChoice(if (type != null) "Who helps $name against $type?" else "Who fills the gaps?", picks.firstOrNull(), picks.drop(1).map { it.copy(betterWhen = "you like it more") })
    }

    override fun ownChoice(request: BuilderRequest, speciesId: String, place: Int?, cancel: () -> Unit): OwnVerdict {
        val at = place ?: request.slots.indexOfFirst { it.speciesId == null }
        val rest = request.slots.filter { it.speciesId != null }
        val set = TeamSearch(brain).setsFor(speciesId, rest).firstOrNull()
        if (at < 0 || set == null || rest.any { it.speciesId == set.speciesId }) return OwnVerdict(speciesId, OwnFit.RISKY, emptyList(), emptyList(), null, null, null, "It can't join this team")
        val slots = request.slots.toMutableList().also { it[at] = set }
        val gain = brain.score(slots, cancel).total - brain.score(request.slots, cancel).total
        val line = Reason("own", if (gain >= 0) "The team scores higher with it" else "The team scores lower with it")
        return OwnVerdict(speciesId, if (gain >= 0) OwnFit.GREAT else OwnFit.CATCH, listOfNotNull(line.takeIf { gain >= 0 }), listOfNotNull(line.takeIf { gain < 0 }), at, slots, gain)
    }
}
