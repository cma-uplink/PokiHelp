package app.pokihelp.feature.teams.page

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.threatCardLine
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.teams.ThreatSummary
import app.pokihelp.feature.teams.threatLabel

/** Each foe with how many of the team beat it. A row opens Damage for that foe ([onOpenFoe] gets its key). [updating]: newer rows are on their way. */
@Composable
internal fun ThreatsTab(part: ThreatsPart, updating: Boolean, onOpenFoe: (foe: String) -> Unit) = PixelCard {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelText("Meta threats", Modifier.weight(1f), maxLines = Int.MAX_VALUE)
        UpdatingText(updating)
        StatusTag(foesLabel(part.foes), PixelIcons.info, StatusTone.NEUTRAL)
    }
    if (part.foes is Foes.Top) Text(threatCardLine(realUsage = part.foes.label != null), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (!part.hasTeam) Text("Add Pokémon to see how your team handles them.", style = MaterialTheme.pokiType.body)
    else if (part.rows.isEmpty()) Text("There is no list of top Pokémon to check against yet.", style = MaterialTheme.pokiType.body)
    part.rows.forEach { row -> ThreatRow(row.summary) { onOpenFoe(row.foe) } }
}

/** Where the foes come from: the usage source, "Sample", or the team's name. */
internal fun foesLabel(foes: Foes): String = when (foes) {
    is Foes.Top -> foes.label ?: SAMPLE_LABEL
    is Foes.Team -> foes.name
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThreatRow(s: ThreatSummary, onOpen: () -> Unit) {
    val (icon, tone) = when (s.level) {
        ThreatLevel.DANGER -> PixelIcons.warn to StatusTone.BAD
        ThreatLevel.WATCH -> PixelIcons.shield to StatusTone.WARN // one answer: thin cover, not "time"
        ThreatLevel.HANDLED -> PixelIcons.check to StatusTone.GOOD
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open damage") { onOpen() }
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(s.species.spriteId, s.species.types.first(), 40.dp, contentDescription = null)
        // FlowRow: the tag drops under a long name at narrow widths instead of squeezing it.
        FlowRow(
            Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(breakAfterHyphen(s.species.name), Modifier.realName(s.species.name), style = MaterialTheme.pokiType.body)
            StatusTag(threatLabel(s), icon, tone)
        }
        PixelIcon(PixelIcons.chevronRight, null)
    }
}
