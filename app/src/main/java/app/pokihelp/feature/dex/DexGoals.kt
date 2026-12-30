package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.SetContext
import app.pokihelp.core.domain.brain.repairSet
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.calcSideFromSlot
import app.pokihelp.feature.calc.sideToSlot
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.page.EXACT_GOALS
import app.pokihelp.feature.teams.page.GoalsSheet
import app.pokihelp.feature.teams.page.MakeSpreadPart
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** "Style and goals" on the Stats tab: [onOpen] opens it; [made]: the set it made in words, null before; [onAdd] puts that set on a team. */
class SpreadGoals(val onOpen: () -> Unit, val made: String? = null, val onAdd: () -> Unit = {})

internal const val ADD_THIS_SET = "Add this set to a team"

@Composable
internal fun SpreadGoalsRows(goals: SpreadGoals) {
    PixelButton(EXACT_GOALS, goals.onOpen, Modifier.fillMaxWidth().padding(bottom = 8.dp), style = PixelButtonStyle.Secondary)
    goals.made?.let {
        Text(it, style = MaterialTheme.pokiType.body)
        TextLink(ADD_THIS_SET, goals.onAdd, atEnd = false)
    }
}

/** "Earthquake, Dragon Claw, Protect · Life Orb": the moves and the item of [set]. */
internal fun setWords(data: GameData, set: TeamSlot): String = listOfNotNull(
    set.moves.mapNotNull { id -> id?.let { data.movesById[it]?.name } }.joinToString(", ").ifEmpty { null }, set.item?.let { data.itemsById[it]?.name },
).joinToString(" · ")

/** A set across rotation and process death; one that can't be read is none. */
internal val madeSetSaver = Saver<TeamSlot?, String>({ s -> s?.let { Json.encodeToString(TeamSlot.serializer(), it) } }, { t -> runCatching { Json.decodeFromString(TeamSlot.serializer(), t) }.getOrNull() })

/**
 * The set [speciesId]'s page starts from: its most used moves, ability and item with the points and nature tried on the page. With nothing
 * tried yet it has the usual spread, so "before" is a set people play and not one without Stat Points. The page
 * shows one form, so a base form never gets its own Mega Stone; a Mega's holds it. Moves nobody has data on are the brain's own picks.
 * Null when no team can hold it.
 */
internal fun goalsStartSet(b: DefaultTeamBrain, speciesId: String, sp: Stats, nature: Nature): TeamSlot? {
    val data = b.data
    val blank = newMemberSlot(data, speciesId) ?: return null
    val species = data.speciesById.getValue(blank.speciesId!!)
    val usage = b.builds.usageOf(blank)
    val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
    val items = usage?.items.orEmpty().map { it.first.id }.filter { it !in stones && it !in b.bans.items }
    val moves = usage?.moves.orEmpty().map { it.first.id }.filter { it in species.learnset && it !in b.bans.moves }.take(MOVES_PER_SLOT)
        .ifEmpty { b.builds.propose(blank, emptyList()).picks.map { it.move.id }.take(MOVES_PER_SLOT) }
    val usual = usage?.spreads?.firstOrNull().takeIf { sp.total == 0 && nature.plus == null }
    val set = blank.copy(
        ability = blank.ability ?: usage?.abilities.orEmpty().map { it.first.id }.firstOrNull { it in abilityIds(species) } ?: abilityIds(species).firstOrNull(),
        item = blank.item ?: items.firstOrNull(), moves = List(MOVES_PER_SLOT) { moves.getOrNull(it) }, sp = usual?.second ?: sp, nature = usual?.first ?: nature,
    )
    // Each part is the most used on its own; an item that fights the moves gives way to the next one.
    return if (blank.item != null) set else set.copy(item = repairSet(data, set, SetContext(usual = items)).item)
}

/**
 * The team page's "Style and goals" for one Pokémon without a team. It starts from [made], the set it made last, else from the most used
 * set ([goalsStartSet]). [onSet] gets the new set; its points and nature go to the page.
 */
@Composable
internal fun DexGoalsSheet(data: GameData, speciesId: String, made: TeamSlot?, sp: Stats, nature: Nature, onSet: (TeamSlot) -> Unit, onDismiss: () -> Unit) = LoneGoalsSheet(
    data, if (made != null) "Starts from your last set here" else "Starts from its most used set", if (made == null && sp.total == 0) "Usual" else "Now",
    { b -> made ?: goalsStartSet(b, speciesId, sp, nature) }, onSet, onDismiss, speciesId, made,
)

/** "Style and goals" for a set without a team: [startOf] works out the set it starts from ([keys]: what that set hangs on), [from] says where it comes from. */
@Composable
internal fun LoneGoalsSheet(
    data: GameData, from: String, nowLabel: String, startOf: (DefaultTeamBrain) -> TeamSlot?, onSet: (TeamSlot) -> Unit, onDismiss: () -> Unit, vararg keys: Any?,
) {
    val container = LocalAppContainer.current
    val brain by remember(container, data) { container.brainHub.brains(data) }.collectAsStateWithLifecycle(null)
    val b = brain as? DefaultTeamBrain
    // The same live sets the team page asks for, so both judge by the same foes.
    LaunchedEffect(b?.context?.doubles, b?.context?.topN) {
        val c = b?.context ?: return@LaunchedEffect
        try { container.meta.loadLiveSets(c.doubles, data, c.topN) } catch (e: CancellationException) { throw e } catch (e: Exception) { /* the saved data stays */ }
    }
    val start by produceState<TeamSlot?>(null, b, *keys) {
        if (b != null) value = withContext(Dispatchers.Default) { startOf(b) }
    }
    GoalsSheet(onDismiss) {
        val set = start
        if (b == null || set == null) LoadingDots(Modifier.heightIn(min = 40.dp))
        else {
            Text("$from: ${setWords(data, set)}", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val slots = remember(set) { List(TEAM_SIZE) { if (it == 0) set else TeamSlot() } }
            MakeSpreadPart(b, data, slots, 0, onApply = { onSet(set.copy(sp = it)) }, onSet = onSet, judgeTeam = false, nowLabel = nowLabel)
        }
    }
}

/** The calc's Pokémon as the set "Style and goals" starts from: what the calc knows, and its most used moves for the places the calc leaves open. */
internal fun calcGoalsStart(b: DefaultTeamBrain, side: Side): TeamSlot? {
    val usual = goalsStartSet(b, side.speciesId, side.sp, side.nature) ?: return null
    val known = (listOf(side.moveId) + side.setMoves).filterNotNull().distinct()
    val own = sideToSlot(b.data, side)
    return own.copy(ability = own.ability ?: usual.ability, sp = side.sp, nature = side.nature, moves = (known + usual.moves.filterNotNull()).distinct().take(MOVES_PER_SLOT).let { m -> List(MOVES_PER_SLOT) { m.getOrNull(it) } })
}

/** [now] with the [set] "Style and goals" made: the calc keeps its move when the set has it, and the battle state that is not the set's. */
internal fun calcSideWithGoals(data: GameData, set: TeamSlot, now: Side): Side? =
    calcSideFromSlot(data, set, now)?.copy(shiny = now.shiny, setMoves = set.moves.filterNotNull(), intimidate = now.intimidate)
