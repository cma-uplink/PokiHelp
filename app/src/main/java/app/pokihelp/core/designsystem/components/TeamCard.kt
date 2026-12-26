package app.pokihelp.core.designsystem.components

import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.art.PixelIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberPixelPressed
import kotlin.math.floor
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback

data class TeamMember(val spriteId: String?, val primaryType: String, val name: String, val shiny: Boolean = false)

/** The member name of a slot with no Pokémon; such a slot draws a "+" tile. */
internal const val EMPTY_SLOT_NAME = "Empty slot"

/** The list card's tile size in dp for a sprite row [innerDp] wide: six tiles and five 8dp gaps, at most 44. */
internal fun teamSlotDp(innerDp: Float): Int = minOf(44, floor((innerDp - 40) / 6).toInt())

/** Exactly six entries: each member, null for an empty slot (named [EMPTY_SLOT_NAME], no sprite) and for each missing one. */
internal fun cardSlots(members: List<TeamMember>): List<TeamMember?> =
    List(6) { i -> members.getOrNull(i)?.takeUnless { it.spriteId == null && it.name == EMPTY_SLOT_NAME } }

/**
 * Card with the team name (Inter 600 15), score (Departure Mono 18) and six tiles: a sprite or, for a free slot, a "+" (frame 30).
 * UI wave B18/A9: [leading] (a grade tile) starts the title row, [subtitle] sits under the name on one line (its wordings longest
 * first, "Doubles · M-D · edited 2 h ago" then shorter; the first that fits shows), and the six tiles spread over the full width.
 */
@Composable
fun TeamCard(
    name: String, score: Int?, members: List<TeamMember>, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null, onLongClickLabel: String? = null, // a long press (with onClick) and its TalkBack action name
    leading: (@Composable () -> Unit)? = null, subtitle: List<String> = emptyList(), leadingSpoken: String? = null, // leadingSpoken: what the tile says ("Grade S, 91 of 100")
    trailing: (@Composable () -> Unit)? = null, // e.g. an options button at the end of the title row
) {
    val c = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val press = rememberPixelPressed(interaction)
    val fire = rememberFeedback()
    Column(
        modifier.fillMaxWidth().pixelSurface(
            shape = PixelShapes.c8, fill = MaterialTheme.pokiColors.raisedFill, depth = depthForShadow(4.dp), pressed = onClick != null && press,
        ).then(
            if (onClick == null) Modifier
            else if (onLongClick == null) Modifier.clickable(interaction, null, role = Role.Button) { fire(Feedback.Tap); onClick() }
            // No long-press kind in Feedback: Select is the pick tick, and it follows the Haptics and Sounds settings like Tap.
            else Modifier.combinedClickable(
                interaction, null, role = Role.Button, onLongClickLabel = onLongClickLabel,
                onLongClick = { fire(Feedback.Select); onLongClick() },
            ) { fire(Feedback.Tap); onClick() },
        )
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(name, score?.let { "score $it" }, leadingSpoken, subtitle.firstOrNull()).joinToString(", ") + ", " + members.joinToString { it.name }
            }
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) { Box(Modifier.clearAndSetSemantics {}) { leading() }; Spacer(Modifier.width(8.dp)) }
            // At most two lines, so cards side by side stay alike; the placing ("· 1st") is kept and the name before it shortened.
            // The card speaks the full name.
            val style = MaterialTheme.pokiType.cardTitle
            // The app's shared measurer (one per list, not one per card); a card outside the theme makes its own.
            val measurer = rowMetrics().measurer ?: rememberTextMeasurer()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val w = constraints.maxWidth
                    val shown = remember(name, style, w, measurer) {
                        shortenKeepingTail(name) { measurer.measure(it, style, constraints = Constraints(maxWidth = w)).lineCount <= 2 }
                    }
                    Text(shown, style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (subtitle.isNotEmpty()) BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val sub = MaterialTheme.pokiType.body
                    val w = constraints.maxWidth
                    val shown = remember(subtitle, sub, w, measurer) {
                        subtitle.firstOrNull { measurer.measure(it, sub, maxLines = 1, softWrap = false).size.width <= w } ?: subtitle.last()
                    }
                    Text(shown, style = sub, color = c.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
            if (score != null) Text(score.toString(), style = MaterialTheme.pokiType.numberDense)
            trailing?.invoke()
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Square whole-dp tiles, at most 44, so six always fit (the row is about 304dp on a 360dp phone).
            val slot = teamSlotDp(maxWidth.value).dp
            // Spread over the full width (the tiles stop at 44 dp, so a wide card no longer leaves a blank end).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                cardSlots(members).forEach { m ->
                    if (m != null) SpriteSlot(m.spriteId, m.primaryType, slot, shiny = m.shiny, contentDescription = null, peekable = false)
                    else FreeSlotTile(slot)
                }
            }
        }
    }
}

/** A free slot: solid edge (dashes mean a guess), a small "+". Decorative: the card's tap opens the team and the card speaks its members. */
@Composable
private fun FreeSlotTile(size: Dp) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).pixelSurface(shape = PixelShapes.c4, fill = c.background, borderColor = c.outlineVariant, depth = SlabDepth.None),
        contentAlignment = Alignment.Center,
    ) { PixelIcon(PixelIcons.plus, null, size = 12.dp, tint = c.onSurfaceVariant) }
}

/**
 * [name] when [fits]; else, when it ends in a " · " part (a tournament placing), the words before it cut short with "…" so
 * that part is never cut. Without one, [name] as it is (the text ellipsizes).
 */
internal fun shortenKeepingTail(name: String, fits: (String) -> Boolean): String {
    if (fits(name)) return name
    val cut = name.lastIndexOf(" · ").takeIf { it > 0 } ?: return name
    val words = name.substring(0, cut).split(' ')
    val tail = name.substring(cut)
    for (n in words.size - 1 downTo 1) words.take(n).joinToString(" ").plus("…").plus(tail).let { if (fits(it)) return it }
    return words.first() + "…" + tail
}

@Composable
internal fun TeamCardSamples() = Column(Modifier.padding(16.dp)) {
    // Handoff §5 sample team "Rain Balance" (score 89). Sprites load at runtime; previews show silhouettes.
    TeamCard("Rain Balance", 89, listOf(
        TeamMember("garchomp", "dragon", "Garchomp"), TeamMember("incineroar", "fire", "Incineroar"),
        TeamMember("rillaboom", "grass", "Rillaboom"), TeamMember("sneasler", "fighting", "Sneasler"),
        TeamMember("pelipper", "water", "Pelipper"), TeamMember("greninja", "water", "Greninja"),
    ))
}

@Preview(showBackground = true) @Composable private fun TeamLight() = PokiHelpTheme(darkTheme = false) { Surface { TeamCardSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TeamDark() = PokiHelpTheme(darkTheme = true) { Surface { TeamCardSamples() } }
