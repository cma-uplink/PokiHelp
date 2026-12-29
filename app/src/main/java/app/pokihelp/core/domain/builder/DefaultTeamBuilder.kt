package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.applyChanges
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Stands in for an engine that is not joined yet: the page says that the search can't run. */
private fun notJoined(what: String): Nothing = throw IllegalStateException("The builder's $what is not joined yet")

/**
 * The builder over one [brain]. Each question goes to its engine; every team in an answer is then checked once more with [fits] (the request's
 * locks, its limit, the main Pokémon and the only speed setter), and what breaks one is left out, whatever the engine said.
 *
 * JOIN: the engines' own functions become the defaults here, and nowhere else: `::builderCheck`, `::builderImprove`, `::builderChoose`,
 * `::builderOwnChoice`, `::builderStep`, `::builderFinish`, and for [fits] `LockGuard.of(brain.data, request, owned).allows(slots)`.
 */
class DefaultTeamBuilder(
    private val brain: DefaultTeamBrain,
    private val checks: (DefaultTeamBrain, BuilderRequest) -> BuilderCheck = { _, _ -> BuilderCheck() },
    private val improves: (DefaultTeamBrain, BuilderRequest, cancel: () -> Unit, onProgress: (BuilderProgress) -> Unit) -> BuilderResult = { _, _, _, _ -> notJoined("improve") },
    private val chooses: (DefaultTeamBrain, BuilderRequest, place: Int?, cancel: () -> Unit) -> BuilderChoice = { _, _, _, _ -> notJoined("choice") },
    private val owns: (DefaultTeamBrain, BuilderRequest, speciesId: String, place: Int?, cancel: () -> Unit) -> OwnVerdict = { _, _, _, _, _ -> notJoined("own choice") },
    private val steps: (DefaultTeamBrain, BuilderRequest, BuildStep, cancel: () -> Unit) -> StepView = { _, _, _, _ -> notJoined("step") },
    private val finishes: (DefaultTeamBrain, BuilderRequest, cancel: () -> Unit, onProgress: (BuilderProgress) -> Unit) -> FinishedTeams = { _, _, _, _ -> notJoined("finish") },
    private val fits: (DefaultTeamBrain, BuilderRequest, List<TeamSlot>) -> Boolean = { _, _, _ -> true },
) : TeamBuilder {
    override fun check(request: BuilderRequest): BuilderCheck = checks(brain, request)

    override fun improve(request: BuilderRequest, cancel: () -> Unit, onProgress: (BuilderProgress) -> Unit): BuilderResult {
        val r = improves(brain, request, cancel, onProgress)
        val safe = r.copy(more = r.more.filter { fits(brain, request, applyChanges(request.slots, listOf(it))) }, choice = r.choice?.let { checked(request, it) })
        if (fits(brain, request, applyChanges(request.slots, r.changes))) return safe
        val kept = r.changes.fold(emptyList<Change>()) { all, c -> (all + c).takeIf { fits(brain, request, applyChanges(request.slots, it)) } ?: all }
        // The lines on what it beats and gives up were about all the changes together.
        return safe.copy(changes = kept, after = if (kept.isEmpty()) r.before else scoreOf(request.slots, kept, cancel), gains = emptyList(), costs = emptyList())
    }

    override fun scoreOf(slots: List<TeamSlot>, changes: List<Change>, cancel: () -> Unit): TeamScore = brain.score(applyChanges(slots, changes), cancel)

    override fun choose(request: BuilderRequest, place: Int?, cancel: () -> Unit): BuilderChoice = checked(request, chooses(brain, request, place, cancel))

    /** Picked by hand, a Pokémon is always allowed: only what is locked can stand in its way. */
    override fun ownChoice(request: BuilderRequest, speciesId: String, place: Int?, cancel: () -> Unit): OwnVerdict {
        val v = owns(brain, request, speciesId, place, cancel)
        val byHand = request.copy(limit = ChangeLimit.ANY, ownedOnly = false, exclude = emptySet())
        return if (v.slots == null || fits(brain, byHand, v.slots)) v else v.copy(place = null, slots = null, gain = null, impossible = v.impossible ?: PLACE_LOCKED)
    }

    override fun step(request: BuilderRequest, step: BuildStep, cancel: () -> Unit): StepView {
        val v = steps(brain, request, step, cancel)
        return v.copy(slots = v.slots.takeIf { fits(brain, request, it) } ?: request.slots, choices = v.choices.map { checked(request, it) })
    }

    override fun finish(request: BuilderRequest, cancel: () -> Unit, onProgress: (BuilderProgress) -> Unit): FinishedTeams =
        finishes(brain, request, cancel, onProgress).let { f -> f.copy(teams = f.teams.filter { fits(brain, request, it.slots) }) }

    /** [c] without the picks that break the request; the next best takes the place of the best one. */
    private fun checked(request: BuilderRequest, c: BuilderChoice): BuilderChoice {
        val all = listOfNotNull(c.best) + c.alsoGood
        val left = all.filter { fits(brain, request, it.slots) }
        return if (left.size == all.size) c else c.copy(best = left.firstOrNull()?.copy(betterWhen = null, betterAt = emptyList(), worseAt = emptyList()), alsoGood = left.drop(1))
    }

    companion object {
        const val PLACE_LOCKED = "Every place it could take is locked. Unlock a Pokémon first."
    }
}

/**
 * Where every screen gets its builder and the styles that can be offered, over the brain of the team it is for ([brains]: BrainHub.brains).
 * [styles]: JOIN: `::buildableStyles` becomes the default. A new brain (another Top N, "Don't suggest" or owned list) gives a new builder.
 */
class BuilderHub(
    private val brains: (GameData, String?) -> Flow<TeamBrain>,
    private val builder: (DefaultTeamBrain) -> TeamBuilder = { DefaultTeamBuilder(it) },
    private val styles: (DefaultTeamBrain, String?) -> List<BuilderStyle> = { _, _ -> BuilderStyle.entries },
) {
    /** The builder for team [teamId] (null: no team yet), whose own "Don't suggest" list holds too. */
    fun builders(data: GameData, teamId: String? = null): Flow<TeamBuilder> = brains(data, teamId).filterIsInstance<DefaultTeamBrain>().map { builder(it) }

    /** The styles that can be built around the main Pokémon [main] (null: any team). */
    fun styles(data: GameData, teamId: String? = null, main: String? = null): Flow<List<BuilderStyle>> =
        brains(data, teamId).filterIsInstance<DefaultTeamBrain>().map { styles(it, main) }.distinctUntilChanged().flowOn(Dispatchers.Default)
}
