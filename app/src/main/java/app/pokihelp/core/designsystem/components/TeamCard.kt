package app.pokihelp.core.designsystem.components

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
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
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberPixelPressed
import kotlin.math.floor
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback

data class TeamMember(val spriteId: String?, val primaryType: String, val name: String)

/** Card with the team name (Inter 600 15), score (Departure Mono 18) and six sprite slots. */
@Composable
fun TeamCard(
    name: String, score: Int?, members: List<TeamMember>, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null, // e.g. an options button at the end of the title row
) {
    val c = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val press = rememberPixelPressed(interaction)
    val fire = rememberFeedback()
    Column(
        modifier.fillMaxWidth().pixelSurface(
            shape = PixelShapes.c6, fill = MaterialTheme.pokiColors.slabFill, shadowColor = MaterialTheme.pokiColors.cardShadow,
            depth = depthForShadow(4.dp), edgeColor = MaterialTheme.pokiColors.cardEdge, pressProgress = if (onClick != null) press else 0f,
        ).then(if (onClick != null) Modifier.clickable(interaction, null, role = Role.Button) { fire(Feedback.Tap); onClick() } else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = "$name${score?.let { ", score $it" } ?: ""}, " + members.joinToString { it.name } }
            .padding(Dense.cardPad),
        verticalArrangement = Arrangement.spacedBy(Dense.cardGap),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            // At most two lines, so cards side by side stay alike; the card speaks the full name.
            Text(name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (score != null) Text(score.toString(), style = MaterialTheme.pokiType.number22)
            trailing?.invoke()
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Square slots: whole dp, at most 48, so six always fit (card interior is about 300dp on a 360dp phone).
            val slot = floor((maxWidth.value - 5 * 6) / 6).dp.coerceAtMost(48.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                members.take(6).forEach { SpriteSlot(it.spriteId, it.primaryType, slot, contentDescription = null) }
            }
        }
    }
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
