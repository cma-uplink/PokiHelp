package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.tourSpot
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.brain.SlotUsage

/** One thing the calc needs to know. */
internal enum class Ask { ATTACKER, MOVE, DEFENDER }

/** The questions in the order they are answered, each with its words. [goal] null: how much damage a hit does. */
internal fun calcQuestions(goal: ReverseGoal?): List<Pair<Ask, String>> = when (goal) {
    null -> listOf(Ask.ATTACKER to "Who attacks?", Ask.MOVE to "With which move?", Ask.DEFENDER to "Who gets hit?")
    ReverseGoal.SURVIVE -> listOf(Ask.DEFENDER to "Who must survive?", Ask.ATTACKER to "Who attacks?", Ask.MOVE to "With which move?")
    ReverseGoal.KO -> listOf(Ask.ATTACKER to "Who attacks?", Ask.MOVE to "With which move?", Ask.DEFENDER to "Who must go down?")
}

/** A Pokémon's set in one line: "Life Orb · Adamant · 2 HP 32 Atk 32 Spe". */
internal fun setLine(side: Side, view: SideView): String = listOf(view.itemName, side.nature.displayName, spOnly(side.sp)).joinToString(" · ")

/** What the entry asks its page for. */
internal class EntryActions(val pickPokemon: (CalcSide) -> Unit, val pickMove: () -> Unit, val openSet: (CalcSide?) -> Unit, val pickHelper: () -> Unit = {})

/**
 * What goes in, as numbered questions one under the other: who attacks, with what, who gets hit. Each Pokémon has its set in one line
 * under it, and "Edit set" opens the whole of it in place. [openSet] is the side whose set stands open.
 */
@Composable
internal fun CalcEntry(
    state: CalcUiState, actions: CalcActions, goal: ReverseGoal?, openSet: CalcSide?, entry: EntryActions, modifier: Modifier = Modifier,
    slotUsage: (Species) -> SlotUsage? = { null }, conditionsOpen: Boolean = false, firstNumber: Int = 1,
) {
    val asks = calcQuestions(goal)
    val lastPokemon = asks.indexOfLast { it.first != Ask.MOVE }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        asks.forEachIndexed { i, (ask, question) ->
            val spot = when { goal != null -> null; ask == Ask.MOVE -> TourSpot.CalcMove; ask == Ask.ATTACKER -> TourSpot.CalcAttacker; else -> TourSpot.CalcDefender }
            Column(Modifier.fillMaxWidth().tourSpot(spot), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Changing the two over belongs to the second Pokémon: by then both are known.
                Question(firstNumber + i, question, if (i == lastPokemon && state.canSwap) actions::onSwap else null, roomAbove = asks.getOrNull(i - 1)?.first == Ask.MOVE)
                when (ask) {
                    Ask.MOVE -> {
                        MoveRow(state, entry.pickMove)
                        MoveHits(state, actions)
                        MoveAsks(state, actions, entry.pickHelper)
                    }
                    else -> {
                        val side = if (ask == Ask.ATTACKER) CalcSide.ATTACKER else CalcSide.DEFENDER
                        PokemonEntry(state, actions, side, question, openSet == side, entry, slotUsage, conditionsOpen)
                    }
                }
            }
        }
    }
}

/** A question with its number, and the swap at the end of its line. Not [roomAbove]: "Edit set" stands right over it, so the line is higher and the two 48dp targets never overlap. */
@Composable
internal fun Question(number: Int, text: String, onSwap: (() -> Unit)? = null, roomAbove: Boolean = true) = Row(
    Modifier.zIndex(if (onSwap != null) 1f else 0f).fillMaxWidth().padding(top = 4.dp).heightIn(min = if (onSwap != null && !roomAbove) 40.dp else 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val t = MaterialTheme.pokiType
    Text("$number", style = t.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(text, Modifier.weight(1f).semantics { heading() }, style = t.cardTitle)
    if (onSwap != null) TextLink("Swap", onSwap, Modifier.drawnHeight(20.dp).padding(horizontal = 12.dp), spoken = "Swap attacker and defender")
}

@Composable
private fun PokemonEntry(
    state: CalcUiState, actions: CalcActions, side: CalcSide, question: String, open: Boolean, entry: EntryActions, slotUsage: (Species) -> SlotUsage?, conditionsOpen: Boolean,
) {
    val attacker = side == CalcSide.ATTACKER
    val view = if (attacker) state.attacker else state.defender
    val s = if (attacker) state.inputs.attacker else state.inputs.defender
    val name = displayName(view.species)
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    SelectRow(question, { entry.pickPokemon(side) }, labelShown = false, leadingWidth = 40.dp, leading = {
        SpriteSlot(view.species.spriteId, view.species.types.first(), 40.dp, Modifier.padding(vertical = 4.dp), shiny = shownShiny(side, s), contentDescription = null)
    }) { colour -> Text(name, style = t.cardTitle, color = colour, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    Row(
        Modifier.zIndex(1f).fillMaxWidth().drawnHeight(40.dp * maxOf(1f, LocalDensity.current.fontScale)).heightIn(min = 48.dp)
            .pixelClickable(role = Role.Button, onClickLabel = if (open) "Close the set" else "Edit the set") { entry.openSet(if (open) null else side) }
            .semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed"; contentDescription = "$name's set" }
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(setLine(s, view), Modifier.weight(1f), style = t.caption, color = c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(if (open) "Done" else "Edit set", style = t.label, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = c.onSurface)
    }
    AnimatedVisibility(open, enter = pokiExpandEnter(), exit = pokiExpandExit()) {
        val usage = remember(slotUsage, view.species) { slotUsage(view.species) }
        SidePanel(state, actions, side, Modifier.padding(bottom = 8.dp), conditionsOpen, usage)
    }
}

/** The move: its type, name and power. A set without an attack asks for one. */
@Composable
private fun MoveRow(state: CalcUiState, onPick: () -> Unit) {
    val move = state.move
    if (state.noMove) return SelectRow("Move", "Choose a move", onPick, labelShown = false, empty = true)
    SelectRow("Move", onPick, labelShown = false, leadingWidth = 40.dp, leading = { TypeIcon(move.type, size = 20.dp, nameOnLongPress = false) }) { colour ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(move.name, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.cardTitle, color = colour, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(moveFacts(move, state.inputs.field.doubles, state.hitRange != null), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }
}
