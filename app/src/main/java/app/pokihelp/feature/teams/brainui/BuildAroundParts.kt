package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.AnchorProfile
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.displayName

/** Build around (spec 2026-12-25): Best 6 with one chosen Pokémon kept and partners picked for it. */
internal const val BUILD_AROUND_TITLE = "Build around"
internal const val BUILD_AROUND_ROW = "Build around a Pokémon"
internal const val YOUR_PICK = "Your pick"
internal const val BUILD_AROUND_HELP =
    "Picks partners that cover its weak spots and bring what it lacks, using common VGC team-building practice. These are guides, not rules."

/** The "?" text while building around a Pokémon. */
internal val BuildAroundHelp = HelpTopic(BUILD_AROUND_TITLE, listOf(BUILD_AROUND_HELP))

/** The top bar's title: "Build around" with an anchor, else "Best 6". */
fun bestSixTitle(anchor: String?): String = if (anchor != null) BUILD_AROUND_TITLE else BEST_SIX_NAME

/** The anchor's needs in one line: "Trick Room, Fake Out, Covers Ice and Fairy" (the "Covers" needs folded into one). */
internal fun needsLine(needs: List<String>): String {
    val covers = needs.filter { it.startsWith(COVERS) }.map { it.removePrefix(COVERS) }
    val rest = needs.filterNot { it.startsWith(COVERS) }
    val folded = when (covers.size) {
        0 -> null
        1 -> COVERS + covers[0]
        else -> COVERS + covers.dropLast(1).joinToString(", ") + " and " + covers.last()
    }
    return (rest + listOfNotNull(folded)).joinToString(", ")
}

private const val COVERS = "Covers "

/** A partner's reasons: why it was picked for the anchor first, then the team reasons, three at most and no text twice. */
internal fun memberReasons(pick: MemberPick, max: Int = 3): List<Reason> =
    (pick.anchorReasons + pick.reasons).distinctBy { it.text }.take(max)

/** Best 6 idle, no anchor: opens the species picker. One 48 dp card with the teams icon and a chevron. */
@Composable
internal fun BuildAroundRow(onClick: () -> Unit) = PixelCard(onClick = onClick, chevron = true) {
    Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(PixelIcons.teams, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(BUILD_AROUND_ROW, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The anchor: sprite, name and types, with a "Change" text action that opens the species picker. */
@Composable
internal fun AnchorCard(data: GameData, anchorId: String, onChange: () -> Unit) {
    val species = data.speciesById[anchorId] ?: return
    val name = displayName(species)
    val t = MaterialTheme.pokiType
    PixelCard {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            SpriteSlot(species.spriteId, species.types.first(), Sprites.row, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                TypeChipFlow { species.types.forEach { TypeChip(it) } }
            }
            // A text action, not a second button: the gold Build team in the bar stays the one action.
            Box(
                Modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onChange).semantics { contentDescription = "Change $name" }
                    .padding(horizontal = Spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                Text("Change", style = t.body, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The anchor's profile: what it brings, what to watch out for, what partners should bring. Each line is one line; empty sections hide. */
@Composable
internal fun AnchorProfileSections(profile: AnchorProfile) {
    if (profile.strengths.isNotEmpty()) ProfileSection({ SectionLabel("What it brings") }) { profile.strengths.forEach { ReasonLine(it, oneLine = true) } }
    if (profile.limits.isNotEmpty()) ProfileSection({ SectionLabel("Watch out for") }) { profile.limits.forEach { ReasonLine(it, oneLine = true) } }
    if (profile.needs.isNotEmpty()) ProfileSection({ SectionLabel("Partners should bring") }) {
        ReasonLine(Reason("anchor:needs", needsLine(profile.needs)), oneLine = true)
    }
}

@Composable
private fun ProfileSection(label: @Composable () -> Unit, lines: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
    label()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { lines() }
}

/** The anchor's member card tag. */
@Composable
internal fun YourPickTag(modifier: Modifier = Modifier) = StatusBadge(YOUR_PICK, PixelIcons.star, StatusTone.GOOD, modifier)
