package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.GuessTag
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.domain.ALL_TYPES
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import app.pokihelp.feature.teams.previewTeam
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.feature.teams.weakness.timesText

/**
 * The 18 defending types and how many of the six hit each super effectively, in the grid Defense shares ([TypeCountGrid], wave 3
 * item 12): the gaps get a row each on top (up to [SUMMARY_ROWS_MAX]) with "Find moves", then every type as a tile whose red edge
 * says a gap and teal edge two or more. [fixes]: the sheet with moves that would close the gaps, while its argument is true; null
 * without the brain.
 */
@Composable
internal fun OffenseTab(part: OffensePart, updating: Boolean, fixes: (@Composable (open: Boolean, onClose: () -> Unit) -> Unit)? = null) {
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var fixing by rememberSaveable { mutableStateOf(false) }
    if (!part.attacks) {
        Muted(if (part.filled == 0) "Add Pokémon to see what your team hits hard." else "Pick attacking moves to see what your team hits hard.")
        return
    }
    UpdatingText(updating)
    val gaps = part.gaps
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        OneLineText(if (gaps.isEmpty()) ALL_COVERED else NOTHING_SE, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
        StatusBadge(offenseWord(gaps.size), if (gaps.isEmpty()) StatusTone.GOOD else if (gaps.size >= 3) StatusTone.BAD else StatusTone.WARN)
    }
    if (part.guessed.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        GuessTag()
        OneLineText("${nameList(part.guessed)} ${if (part.guessed.size == 1) "has" else "have"} no moves yet and ${if (part.guessed.size == 1) "counts" else "count"} by type.", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    }
    fixes?.invoke(fixing) { fixing = false }
    if (gaps.isNotEmpty() && gaps.size <= SUMMARY_ROWS_MAX) Column(verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        gaps.forEach { tile -> ProblemTypeRow(tile.type, "0 hit it", gapBest(tile), offenseWords(tile)) { opened = tile.type } }
    }
    if (gaps.isNotEmpty() && fixes != null) PixelButton(
        "Find moves", { fixing = true }, Modifier.fillMaxWidth(),
        style = PixelButtonStyle.Secondary, icon = PixelIcons.search,
        spokenText = if (gaps.size == 1) "Moves that hit ${gaps[0].type} hard" else "Moves that hit these hard",
    )
    GridHeader("All types", OFFENSE_HELP)
    TypeCountGrid(gridOffense(part).map(::offenseCell)) { type -> opened = type }

    part.types.firstOrNull { it.type == opened }?.let { tile ->
        TypeSheet(tile.type, "Hitting ${tile.type}", { opened = null }) {
            Text(offenseSentence(tile), style = MaterialTheme.pokiType.body)
            tile.hits.forEach { r ->
                val (value, icon, tone) = reachTag(r)
                val move = if (r.guess) "No moves yet: guess from its types" else listOfNotNull(r.move?.name, r.note).joinToString(", ").ifEmpty { "No attacking move" }
                MemberRow(r.form, move, value, icon, tone, "${displayName(r.form)}, $move, $value", LocalSlotShiny.current(r.slot))
            }
        }
    }
}

/** The one line when every type is hit hard (B21). */
internal const val ALL_COVERED = "All 18 types hit super-effectively"

/** The headline when some type is not. */
internal const val NOTHING_SE = "Nothing super effective"

/** What the grid's numbers and edges mean, behind the tab's "?" (wave 3 item 6: the intro sentence moved here). */
internal val OFFENSE_HELP = HelpTopic(
    "Offense",
    listOf(
        "Each tile is a defending type. The number is how many of your team hit it super effectively with a move they carry.",
        "Red edge: nobody does, a gap. Teal edge: two or more do.",
        "A Pokémon with no moves yet counts by its own types until you pick moves.",
        "Tap a type to see each one's best move against it.",
    ),
)

/** The grid's tiles in type order, so a type is in the same place as on Defense. */
internal fun gridOffense(part: OffensePart): List<OffenseTile> = ALL_TYPES.mapNotNull { t -> part.types.firstOrNull { it.type == t } }

/** An Offense tile's edge: open for a gap, solid when two or more hit it hard, else plain (one member: thin). */
internal fun offenseEdge(tile: OffenseTile): TileEdge = when {
    tile.gap -> TileEdge.OPEN
    tile.hard >= 2 -> TileEdge.SOLID
    else -> TileEdge.PLAIN
}

/** An Offense tile as the shared grid shows it: how many hit it hard ("2 hit it"), its edge, and the words for TalkBack. */
internal fun offenseCell(tile: OffenseTile): GridCell = GridCell(tile.type, tile.hard, "hit it", offenseEdge(tile), offenseWords(tile))

/** A gap row's muted end: the team's best against it ("best ×1", "all resisted", "no effect"). */
internal fun gapBest(tile: OffenseTile): String = when {
    tile.best >= 1.0 -> "· best ×1"
    tile.best > 0.0 -> "· all resisted"
    else -> "· no effect"
}

/** "3 of 6 hit it super effectively, 1 is a guess", for TalkBack. */
internal fun offenseWords(t: OffenseTile): String = "${t.type}: " +
    (if (t.gap) "nobody hits it super effectively" else "${t.hard} of ${t.hits.size} hit it super effectively") + if (t.guesses > 0) ", ${t.guesses} ${if (t.guesses == 1) "is a guess" else "are guesses"}" else ""

internal fun offenseSentence(t: OffenseTile): String = when {
    !t.gap -> "${t.hard} of ${t.hits.size} hit it super effectively."
    t.best >= 1.0 -> "Nobody hits it super effectively. Your best is normal damage."
    t.best > 0.0 -> "It resists everything you have."
    else -> "Nothing you have can hit it."
}

private fun reachTag(r: Reach): Triple<String, ImageVector, StatusTone> {
    val m = r.multiplier ?: return Triple("None", PixelIcons.minus, StatusTone.NEUTRAL)
    val times = timesText(m)
    return when {
        r.guess -> Triple("$times Guess", PixelIcons.info, StatusTone.NEUTRAL)
        m > 1.0 -> Triple("$times Super", PixelIcons.check, StatusTone.GOOD)
        m == 1.0 -> Triple("$times Normal", PixelIcons.status, StatusTone.NEUTRAL)
        m > 0.0 -> Triple("$times Resisted", PixelIcons.shield, StatusTone.WARN)
        else -> Triple("$times No effect", PixelIcons.immune, StatusTone.BAD)
    }
}

@Composable
private fun TilesPreview(dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    val input = AnalysisInput(previewTeamData, emptySet(), previewTeam.slots, true, null, Foes.Top(emptyList()))
    Surface {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) { DefenseTab(defensePart(input), false) {}; OffenseTab(offensePart(input), false) }
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 1300) @Composable private fun TilesLarge() = TilesPreview(false)
@Preview(showBackground = true, widthDp = 360, heightDp = 1300) @Composable private fun TilesMedium() = TilesPreview(false)
@Preview(showBackground = true, widthDp = 320, heightDp = 1900, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun TilesSmallDark() = TilesPreview(true)
