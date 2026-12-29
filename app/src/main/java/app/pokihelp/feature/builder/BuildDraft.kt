package app.pokihelp.feature.builder

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.feature.teams.brainui.GuidedDraft
import app.pokihelp.feature.teams.brainui.cleaned
import app.pokihelp.feature.teams.brainui.decodeDraft
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A team being built around [main] (a species or Mega form id) that is not saved yet, as it is kept between visits. [disliked]: the ones of [exclude] the player does not like. */
@Serializable
data class BuildDraft(
    val main: String, val slots: List<TeamSlot> = emptyList(), val step: BuildStep = BuildStep.SET, val reached: BuildStep = step,
    val style: BuilderStyle = BuilderStyle.ANY, val exclude: Set<String> = emptySet(), val ownedOnly: Boolean = false, val disliked: Set<String> = emptySet(),
)

private val buildJson = Json { ignoreUnknownKeys = true; coerceInputValues = true }

internal fun encodeBuildDraft(draft: BuildDraft): String = buildJson.encodeToString(BuildDraft.serializer(), draft)

/** The kept draft as [data] knows it now, else the one of the old Step by step ([old]); null when there is none or its Pokémon is gone. */
internal fun decodeBuildDraft(text: String?, old: String?, data: GameData): BuildDraft? {
    if (text.isNullOrBlank()) return decodeDraft(old, data)?.asBuildDraft()
    return runCatching { buildJson.decodeFromString(BuildDraft.serializer(), text) }.getOrNull()?.cleaned(data)
}

/** The draft of the old Step by step with the same team on the nearest step. */
internal fun GuidedDraft.asBuildDraft(): BuildDraft {
    fun near(s: GuidedStep) = when (s) {
        GuidedStep.ANCHOR, GuidedStep.COVERS -> BuildStep.SET
        GuidedStep.WEAK -> BuildStep.HELP
        GuidedStep.MODE -> BuildStep.SUPPORT
        GuidedStep.FILL -> BuildStep.GAPS
    }
    val now = if (complete) BuildStep.FINISH else near(step)
    return BuildDraft(anchorId, team, now, maxOf(now, near(reached)))
}

/** The draft without what [data] no longer has; a lock on an item or ability that is gone goes with it. Null when its Pokémon is gone. */
internal fun BuildDraft.cleaned(data: GameData): BuildDraft? {
    val six = GuidedDraft(main, team = slots).cleaned(data)?.team ?: return null
    val was = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    return copy(
        slots = six.mapIndexed { i, s ->
            val o = was[i]
            s.copy(
                keep = s.keep.filterTo(HashSet()) { s.moves.getOrNull(it) != null },
                locks = s.locks.copy(item = s.locks.item && s.item == o.item, ability = s.locks.ability && s.ability == o.ability, points = s.locks.points && s.sp == o.sp),
            )
        },
        reached = maxOf(reached, step),
    )
}

/** The one kept draft: [read] gives it cleaned for the current data, [save] replaces it (null forgets it). */
class BuildDrafts(val read: suspend () -> BuildDraft?, val save: (BuildDraft?) -> Unit)
