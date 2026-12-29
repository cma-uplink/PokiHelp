package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GUIDED_PICKS
import app.pokihelp.core.domain.brain.GuidedBuild
import app.pokihelp.core.domain.brain.GuidedLane
import app.pokihelp.core.domain.brain.GuidedPick
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.beatenBy
import app.pokihelp.core.domain.brain.beats
import app.pokihelp.core.domain.brain.guidedCoverLines
import app.pokihelp.core.domain.brain.guidedNeedLines
import app.pokihelp.core.domain.brain.guidedPlan
import app.pokihelp.core.domain.brain.guidedWeakLines
import app.pokihelp.core.domain.brain.planCells
import app.pokihelp.core.domain.brain.typedMoveName
import kotlin.math.roundToInt

/** One lane of picks on a step under its [title]: [picks] best first; empty with [note] saying why. */
data class GuidedLaneView(val lane: GuidedLane, val picks: List<GuidedPick>, val note: String? = null, val title: String = lane.label)

/** A foe on a step: the attack that decides it, its rolls in % and how it ends ([ko], null when it does not KO in reach). */
data class GuidedFoe(val name: String, val spriteId: String, val type: String, val move: String, val low: Double, val top: Double, val ko: Pair<String, KoBand>?)

/**
 * What a step shows. [headline]: its one line ("Beats 13 of the top 20"), [caption] under it; [foes]: whom the anchor beats, or who beats it;
 * [lines]: the detail behind the arrow, or what is still open; [score] of the finished team.
 */
data class GuidedStepContent(
    val headline: String? = null, val caption: String? = null, val foes: List<GuidedFoe> = emptyList(), val lines: List<Reason> = emptyList(),
    val lanes: List<GuidedLaneView> = emptyList(), val score: TeamScore? = null,
)

/** The speed plan of the team so far: the anchor's own setter decides, then a partner's, then what the anchor's Speed asks for. */
internal fun teamPlan(anchor: Member, others: List<Member>): SpeedPlan = when {
    Role.TRICK_ROOM in anchor.roles || Role.TAILWIND in anchor.roles -> guidedPlan(anchor)
    others.any { Role.TRICK_ROOM in it.roles } -> SpeedPlan.TRICK_ROOM
    others.any { Role.TAILWIND in it.roles } -> SpeedPlan.TAILWIND
    else -> guidedPlan(anchor)
}

/** What "Play it as" means for the anchor, in a few words. */
internal fun roleLine(role: AnchorRole, anchor: Member): String = when (role) {
    AnchorRole.SWEEP -> "Stays back and cleans up"
    AnchorRole.LEAD -> "Opens and attacks at once"
    AnchorRole.SUPPORT -> "Helps its partners first"
    AnchorRole.AUTO -> when {
        Role.TRICK_ROOM in anchor.roles -> "Sets Trick Room itself"
        Role.TAILWIND in anchor.roles -> "Sets Tailwind itself"
        guidedPlan(anchor) == SpeedPlan.TRICK_ROOM -> "Hits hard under Trick Room"
        guidedPlan(anchor) == SpeedPlan.TAILWIND -> "Moves first in Tailwind"
        else -> "Fits Trick Room or Tailwind"
    }
}

/** "OHKO" when the lowest roll KOs, "Can OHKO" when only a higher one does, then "2HKO"; null when no KO is in reach. */
internal fun koWordOf(hits: Int?, low: Double): Pair<String, KoBand>? = when {
    hits == null -> null
    hits == 1 && low >= 100.0 -> "OHKO" to KoBand.OHKO
    hits == 1 -> "Can OHKO" to KoBand.OHKO
    hits == 2 -> "2HKO" to KoBand.TWO_HKO
    else -> "${hits}HKO" to KoBand.THREE_PLUS
}

private fun foeOf(foe: Member, move: String, low: Double, top: Double, hits: Int?) =
    GuidedFoe(foe.name, foe.form.spriteId, foe.types.first(), move, low, top, koWordOf(hits, low))

/** One step's content, from the engine. [complete]: the finished team, whose grade and open points show. CPU work: call it off the main thread. */
internal fun guidedStepContent(
    g: GuidedBuild, step: GuidedStep, team: List<TeamSlot>, role: AnchorRole = AnchorRole.AUTO, complete: Boolean = false, checkCancel: () -> Unit = {},
): GuidedStepContent {
    val b = g.b
    val anchor = b.member(team[0]) ?: return GuidedStepContent()
    val plan = teamPlan(anchor, b.membersOf(team.drop(1).filter { it.speciesId != null }))
    if (complete) return GuidedStepContent(lines = guidedNeedLines(b.data, g.needs(team)), score = b.score(team, checkCancel))
    val lanes = if (team.all { it.speciesId != null }) emptyList() else lanesFor(g, step, team, anchor, role, plan, checkCancel)
    return when (step) {
        GuidedStep.ANCHOR -> GuidedStepContent(headline = roleLine(role, anchor))
        GuidedStep.COVERS -> {
            val cells = planCells(anchor, plan)
            val cover = g.cover(anchor)
            val beaten = b.threats.indices.filter { it < cells.size && beats(cells[it]) }.sortedByDescending { b.weights[it] }.map { b.threats[it] }
            GuidedStepContent(
                "Beats ${beaten.size} of the top ${b.threats.size}", if (plan == SpeedPlan.TRICK_ROOM) "One against one, under Trick Room" else "One against one",
                beaten.mapNotNull { foe -> cover.hits.firstOrNull { it.foe.slot == foe.slot }?.let { h -> foeOf(foe, typedMoveName(anchor.ability, h.move), h.low, h.top, h.hits) } },
                guidedCoverLines(cover),
            )
        }
        GuidedStep.WEAK -> GuidedStepContent(
            foes = beatenBy(g, anchor, plan).mapNotNull { t -> t.best?.let { h -> foeOf(t.foe, typedMoveName(t.foe.ability, h.attack), h.low, h.top, h.hits) } },
            lines = guidedWeakLines(g.weakSpots(anchor), b.threats.size), lanes = lanes,
        )
        GuidedStep.MODE -> GuidedStepContent(lanes = lanes)
        GuidedStep.FILL -> GuidedStepContent(lines = guidedNeedLines(b.data, g.needs(team)), lanes = lanes)
    }
}

/** The lanes a step offers for the first empty place. */
private fun lanesFor(g: GuidedBuild, step: GuidedStep, team: List<TeamSlot>, anchor: Member, role: AnchorRole, plan: SpeedPlan, checkCancel: () -> Unit): List<GuidedLaneView> {
    fun picks(lane: GuidedLane, limit: Int = GUIDED_PICKS, asPlan: SpeedPlan = plan): List<GuidedPick> { checkCancel(); return g.picks(team, lane, limit, role, checkCancel, asPlan) }
    fun lane(lane: GuidedLane, title: String, picks: List<GuidedPick> = picks(lane)) = GuidedLaneView(lane, picks, if (picks.isEmpty()) emptyLaneNote(lane) else null, title)
    return when (step) {
        GuidedStep.WEAK -> {
            // A partner that can swap back and forth with the anchor stands under Switch loop, with that reason first.
            val (loops, takes) = picks(GuidedLane.SWITCH_IN, GUIDED_PICKS * 2).partition { p -> p.reasons.any { it.key == LOOP_KEY } }
            val loop = loops.take(GUIDED_PICKS).map { p -> p.copy(reasons = p.reasons.sortedBy { it.key != LOOP_KEY }) }
            listOfNotNull(
                lane(GuidedLane.PULL_AWAY, GuidedLane.PULL_AWAY.label),
                lane(GuidedLane.SWITCH_IN, GuidedLane.SWITCH_IN.label, takes.take(GUIDED_PICKS)).takeIf { it.picks.isNotEmpty() || loop.isEmpty() },
                if (loop.isEmpty()) null else GuidedLaneView(GuidedLane.SWITCH_IN, loop, title = "Switch loop"),
            )
        }
        GuidedStep.MODE -> {
            // The other speed plan is offered only while nobody set one: two setters of opposite plans work against each other.
            val other = when (plan) { SpeedPlan.TRICK_ROOM -> SpeedPlan.TAILWIND; SpeedPlan.TAILWIND -> SpeedPlan.TRICK_ROOM; else -> null }
            val set = team.mapNotNull { if (it.speciesId == null) null else g.b.member(it) }.any { Role.TRICK_ROOM in it.roles || Role.TAILWIND in it.roles }
            listOfNotNull(
                lane(GuidedLane.SPEED, when (plan) { SpeedPlan.TRICK_ROOM -> "Sets Trick Room"; SpeedPlan.TAILWIND -> "Sets Tailwind"; else -> GuidedLane.SPEED.label }),
                other?.takeIf { !set }?.let { o -> picks(GuidedLane.SPEED, 2, o).takeIf { it.isNotEmpty() }?.let { GuidedLaneView(GuidedLane.SPEED, it, title = if (o == SpeedPlan.TAILWIND) "Fast instead" else "Slow instead") } },
                lane(GuidedLane.SUPPORT, GuidedLane.SUPPORT.label),
            )
        }
        GuidedStep.FILL -> listOf(lane(GuidedLane.FILL, "Last picks"))
        else -> emptyList()
    }
}

private const val LOOP_KEY = "guided:loop"

/** What an empty lane says. */
internal fun emptyLaneNote(lane: GuidedLane): String = when (lane) {
    GuidedLane.PULL_AWAY -> "No partner in use pulls these attacks away"
    GuidedLane.SWITCH_IN -> "No partner in use takes these attacks safely"
    GuidedLane.SPEED -> "No setter in use fits this plan"
    GuidedLane.SUPPORT -> "The team already has these jobs"
    GuidedLane.FILL -> "No partner in use closes what is left"
}
