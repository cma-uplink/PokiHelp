package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

data class TeamMember(val spriteId: String?, val primaryType: String, val name: String)

/** Card with the team name (Inter Bold 17), score (Departure Mono 22) and six sprite slots. */
@Composable
fun TeamCard(name: String, score: Int?, members: List<TeamMember>, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().pixelSurface(
            shape = PixelShapes.c6, fill = c.surfaceContainerLow, shadowColor = MaterialTheme.pokiColors.cardShadow,
        ).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = "$name${score?.let { ", score $it" } ?: ""}, " + members.joinToString { it.name } }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = MaterialTheme.pokiType.cardTitle)
            if (score != null) Text(score.toString(), style = MaterialTheme.pokiType.number22)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            members.take(6).forEach { SpriteSlot(it.spriteId, it.primaryType, 48.dp, Modifier.weight(1f, fill = false), contentDescription = null) }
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
