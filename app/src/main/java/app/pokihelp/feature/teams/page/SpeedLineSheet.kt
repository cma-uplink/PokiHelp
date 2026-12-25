package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.ExpandedLineSheet
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.WideMark
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf

/**
 * What the expanded Speed line needs beyond the card's rows: [foesWord] names the foes ("the top 50", "their 6"), [foeSource]
 * says where a foe's set comes from, [guessSource] where a foe with no known set does, and [status] what is switched on (the
 * card's own switches, read, never copied).
 */
@Immutable
data class SpeedLineMore(val foesWord: String, val foeSource: String, val guessSource: String, val status: String?)

/** "the top 50" for a top list, "their 6" for one team: how a line names the [n] foes it shows. */
fun speedFoesWord(foes: Foes, n: Int): String = when (foes) {
    is Foes.Top -> "the top $n"
    is Foes.Team -> "their $n"
}

/** Where a foe's set comes from: the ladder's most used, a typical one when it has no data ([guess]), or the chosen team's. */
fun speedFoeSource(foes: Foes, guess: Boolean): String = when {
    guess -> "Typical set: no ladder data for it"
    foes is Foes.Team -> "Set from ${foes.name}"
    else -> "Most common on the ladder"
}

/**
 * A foe at [foeSpeed] against your [mine]: "Moves before 4 of your 6" (", ties with 1"), or "Moves before all of yours" / "Moves
 * after all of yours". [trickRoom] flips who moves first. Null with none of yours.
 */
fun foeSpeedWords(foeSpeed: Int, mine: List<Int>, trickRoom: Boolean): String? {
    if (mine.isEmpty()) return null
    val orders = mine.map { orderOf(foeSpeed, it, trickRoom) }
    val first = orders.count { it == Order.FIRST }
    val ties = orders.count { it == Order.TIE }
    return when {
        first == mine.size -> "Moves before all of yours"
        first == 0 && ties == 0 -> "Moves after all of yours"
        else -> "Moves before $first of your ${mine.size}" + if (ties > 0) ", ties with $ties" else ""
    }
}

/**
 * The nearest of yours ([mine], name to Speed) a foe at [foeSpeed] moves before and after, and any it ties: "Outspeeds Salamence;
 * slower than Garchomp"; in [trickRoom] "Moves before Garchomp; after Salamence". Null with none of yours.
 */
fun foeNeighbourWords(foeSpeed: Int, mine: List<Pair<String, Int>>, trickRoom: Boolean): String? {
    if (mine.isEmpty()) return null
    fun order(m: Pair<String, Int>) = orderOf(foeSpeed, m.second, trickRoom)
    fun nearest(o: Order) = mine.filter { order(it) == o }.minByOrNull { kotlin.math.abs(it.second - foeSpeed) }?.first
    val parts = listOfNotNull(
        nearest(Order.FIRST)?.let { if (trickRoom) "moves before $it" else "outspeeds $it" },
        nearest(Order.LAST)?.let { if (trickRoom) "after $it" else "slower than $it" },
        mine.filter { order(it) == Order.TIE }.map { it.first }.distinct().takeIf { it.isNotEmpty() }?.let { "ties with ${it.joinToString(" and ")}" },
    )
    return parts.joinToString("; ").replaceFirstChar(Char::uppercase)
}

/**
 * One of yours at [mySpeed] against the shown [foes]: "Faster than 31 of the top 50" (", ties with 2"); in [trickRoom], where
 * being faster means moving later, "Moves before 17 of the top 50 in Trick Room". Null without foes.
 */
fun mineSpeedWords(mySpeed: Int, foes: List<Int>, trickRoom: Boolean, foesWord: String): String? {
    if (foes.isEmpty()) return null
    val orders = foes.map { orderOf(mySpeed, it, trickRoom) }
    val first = orders.count { it == Order.FIRST }
    val ties = orders.count { it == Order.TIE }
    val head = if (trickRoom) "Moves before $first of $foesWord in Trick Room" else "Faster than $first of $foesWord"
    return head + if (ties > 0) ", ties with $ties" else ""
}

/** What TalkBack reads for a sprite on the expanded line: "Garchomp, yours, Speed 169". */
fun speedMarkSpoken(r: SpeedRow): String = "${displayName(r.line.species)}, ${if (r.line.slot != null) "yours" else "foe"}, Speed ${r.speed}"

private val SPEED_LINE_HELP = HelpTopic(
    "Speed line",
    listOf(
        "Each Pokémon sits at its Speed, and the one on the right moves first; Trick Room flips it. Yours are above the line, foes " +
            "below, and equal Speeds stack. Scroll sideways, use − and + to spread it out, and tap a sprite to see its set and who it moves before.",
    ),
)

/**
 * The Speed line opened big: every one of [rows] in its own lane, yours above, foes below, the side that moves first on the right
 * ([trickRoom] flips it); it opens on your team. A tapped sprite says its Speed, the set that gives it, where a foe's set comes
 * from, and what it means for you; one of yours can be opened from there ([onEdit]). The card's rows follow, in the same order.
 */
@Composable
internal fun SpeedLineSheet(rows: List<SpeedRow>, trickRoom: Boolean, more: SpeedLineMore, onEdit: (slot: Int) -> Unit, onDismiss: () -> Unit) {
    val shiny = LocalSlotShiny.current
    val marks = remember(rows, shiny) {
        rows.map { r -> WideMark(r.speed.toDouble(), r.line.slot != null, r.line.species.spriteId, r.line.species.types.first(), speedMarkSpoken(r), shiny(r.line.slot)) }
    }
    val mine = remember(rows) { rows.filter { it.line.slot != null } }
    val foes = remember(rows) { rows.filter { it.line.slot == null } }
    ExpandedLineSheet(
        title = "Speed order",
        help = SPEED_LINE_HELP,
        marks = marks,
        reversed = trickRoom,
        caption = if (foes.isEmpty()) "Your team by Speed" else "Yours above, foes below",
        direction = "Moves first",
        ticks = { lo, hi, n -> speedTicks(lo.toInt(), hi.toInt(), n).map { it.toDouble() } },
        tickLabel = { it.toInt().toString() },
        listOrder = rows.indices.toList(), // already in turn order
        onDismiss = onDismiss,
        focus = rows.indices.filter { rows[it].line.slot != null },
        status = more.status,
        detail = { i ->
            val r = rows[i]
            val t = MaterialTheme.pokiType
            val dim = MaterialTheme.colorScheme.onSurfaceVariant
            val slot = r.line.slot
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(r.line.species.spriteId, r.line.species.types.first(), Dense.listSprite, shiny = shiny(slot), contentDescription = null)
                Text(displayName(r.line.species), Modifier.weight(1f), style = t.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(r.speed.toString(), style = t.numberMid, maxLines = 1, softWrap = false)
            }
            Text(speedRowWho(r), style = t.body, color = dim)
            if (slot == null) Text(if (r.line.guess) more.guessSource else more.foeSource, style = t.body, color = dim)
            val meaning = if (slot != null) mineSpeedWords(r.speed, foes.map { it.speed }, trickRoom, more.foesWord)
            else foeSpeedWords(r.speed, mine.map { it.speed }, trickRoom)
            meaning?.let { Text(it, style = t.body) }
            if (slot == null) foeNeighbourWords(r.speed, mine.map { displayName(it.line.species) to it.speed }, trickRoom)?.let { Text(it, style = t.body) }
            if (slot != null) PixelButton("Edit ${displayName(r.line.species)}", { onDismiss(); onEdit(slot) }, maxLines = 1)
        },
        listRow = { i, onTap -> SpeedRowView(rows[i], onEdit, onTap) },
    )
}
