package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.feature.teams.legalSp
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A step-by-step build that is not saved yet, as it is kept between visits. */
@Serializable
data class GuidedDraft(
    val anchorId: String, val role: AnchorRole = AnchorRole.AUTO, val step: GuidedStep = GuidedStep.ANCHOR, val reached: GuidedStep = GuidedStep.ANCHOR,
    val complete: Boolean = false, val team: List<TeamSlot> = emptyList(),
)

private val draftJson = Json { ignoreUnknownKeys = true; coerceInputValues = true }

internal fun encodeDraft(draft: GuidedDraft): String = draftJson.encodeToString(GuidedDraft.serializer(), draft)

/** The kept draft as [data] knows it now; null when there is none, it can't be read or its Pokémon is gone. */
internal fun decodeDraft(text: String?, data: GameData): GuidedDraft? =
    if (text.isNullOrBlank()) null else runCatching { draftJson.decodeFromString(GuidedDraft.serializer(), text) }.getOrNull()?.cleaned(data)

/**
 * The draft without what [data] no longer has: a partner whose species is gone leaves its place empty, gone items, abilities and moves are
 * dropped, points are clamped, and a team that is no longer full is not finished. Null when the anchor itself is gone.
 */
internal fun GuidedDraft.cleaned(data: GameData): GuidedDraft? {
    if (anchorId !in data.speciesById) return null
    val six = (team + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE).map { s ->
        if (s.speciesId == null || s.speciesId !in data.speciesById) TeamSlot()
        else s.copy(
            item = s.item?.takeIf { it in data.itemsById }, ability = s.ability?.takeIf { it in data.abilitiesById },
            moves = s.moves.map { m -> m?.takeIf { it in data.movesById } }, sp = legalSp(data, s.sp),
        )
    }
    return copy(team = six, complete = complete && six.all { it.speciesId != null }, reached = maxOf(reached, step))
}

/** The one kept draft: [read] gives it cleaned for the current data, [save] replaces it (null forgets it). */
class GuidedDrafts(val read: suspend () -> GuidedDraft?, val save: (GuidedDraft?) -> Unit)
