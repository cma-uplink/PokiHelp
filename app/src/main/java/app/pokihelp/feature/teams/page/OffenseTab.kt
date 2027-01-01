package app.pokihelp.feature.teams.page

import app.pokihelp.feature.guide.LESSON_IMPROVE
import androidx.compose.foundation.layout.Box
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.GuessTag
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.previewTeam
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.feature.teams.weakness.timesText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Offense (T5): how many types are not covered, then the 18 defending types as tiles with how many of the six hit each super
 * effectively: a red edge for a gap, a teal one for two or more. A tile opens each one's best move against it and, where the team
 * learns some, the moves that would hit it hard ([hard], worked out when a tile opens). A tap on a Pokémon opens its moves ([onEdit]),
 * a tap on such a move opens it with that move ready to go in ([onMove]).
 */
@Composable
internal fun OffenseTab(part: OffensePart, updating: Boolean, advice: String? = null, hard: (type: String) -> List<HardMove> = { emptyList() }, onMove: (slot: Int, moveId: String) -> Unit = { _, _ -> }, host: FixHost? = null, startOpen: String? = null, onEdit: (slot: Int) -> Unit = {}) {
    var opened by rememberSaveable { mutableStateOf(startOpen) }
    if (!part.attacks) {
        Muted(if (part.filled == 0) "Add Pokémon to see which types your team is strong against." else "Pick attacking moves to see which types your team is strong against.", Modifier.padding(top = Spacing.lg))
        return
    }
    UpdatingText(updating)
    val gaps = part.gaps
    TypeHeadRow(if (gaps.isEmpty()) ALL_COVERED else if (gaps.size == 1) "1 type not covered" else "${gaps.size} types not covered", if (gaps.isEmpty()) StatusTone.GOOD else StatusTone.BAD, OFFENSE_HELP)
    if (part.guessed.isNotEmpty()) Row(Modifier.padding(bottom = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        GuessTag()
        Muted("${nameList(part.guessed)} ${if (part.guessed.size == 1) "has" else "have"} no moves yet and ${if (part.guessed.size == 1) "counts" else "count"} by type.", Modifier.weight(1f))
    }
    AdviceLine(advice)
    Box(Modifier.tourSpot(TourSpot.TeamOffense)) { TypeCountGrid(gridOffense(part).map(::offenseCell), "Covered types") { type -> opened = type } }
    part.types.firstOrNull { it.type == opened }?.let { tile ->
        val moves by produceState(emptyList<HardMove>(), tile.type, hard) { value = withContext(Dispatchers.Default) { runCatching { hard(tile.type) }.getOrDefault(emptyList()) } }
        ReachSheet(tile, moves, { opened = null }, { i, id -> opened = null; onMove(i, id) }, host?.closing { opened = null }) { opened = null; onEdit(it) }
    }
}

/** T5a: each one's best move against the type, then for a gap the best changes that close it ([host]), else the moves that hit it hard. */
@Composable
internal fun ReachSheet(tile: OffenseTile, moves: List<HardMove>, onDismiss: () -> Unit, onMove: (slot: Int, moveId: String) -> Unit, host: FixHost? = null, onEdit: (slot: Int) -> Unit) = TypeSheet(tile.type, onDismiss, chip = false) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    SectionLabel("Best move of each")
    tile.hits.forEachIndexed { i, r ->
        if (i > 0) PixelDivider()
        val move = if (r.guess) "No moves yet: guess from its types" else listOfNotNull(r.move?.name, r.note).joinToString(", ").ifEmpty { "No attacking move" }
        val value = r.multiplier?.let(::timesText) ?: "–"
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clearAndSetSemantics { contentDescription = "${displayName(r.form)}, $move, $value"; role = Role.Button; onClick("Open its moves") { onEdit(r.slot); true } }
                .pixelClickable { onEdit(r.slot) },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(r.form.spriteId, r.form.types.first(), Sprites.inline, shiny = LocalSlotShiny.current(r.slot), ownSet = LocalSlotSet.current(r.slot), contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(displayName(r.form), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    r.move?.let { TypeIcon(it.type, size = 14.dp) }
                    Text(move, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(value, style = t.numberDense, color = if (r.hard) statusInk(StatusTone.GOOD) else soft)
        }
    }
    val problem = remember(tile.type) { TeamProblem.Hole(tile.type) }
    val looking = if (host == null || !tile.gap) null else rememberLooking(problem, host.find, true) { host.find(problem, it) }
    if (host != null && looking != null && looking != Looking.Failed) { FixBody(looking, host); return@TypeSheet }
    if (moves.isNotEmpty()) {
        SectionLabel("Super effective moves to add", Modifier.padding(top = Spacing.md))
        moves.forEachIndexed { i, m ->
            if (i > 0) PixelDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}.pixelClickable(role = Role.Button, onClickLabel = "Choose its place") { onMove(m.slot, m.move.id) },
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                TypeIcon(m.move.type, size = 20.dp)
                Text(m.move.name, Modifier.weight(1f), style = t.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(displayName(m.form), style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                SpriteSlot(m.form.spriteId, m.form.types.first(), Sprites.inline, shiny = LocalSlotShiny.current(m.slot), ownSet = LocalSlotSet.current(m.slot), contentDescription = null)
            }
        }
    }
}

/** The one line when there is a super effective move for every type (B21). */
internal const val ALL_COVERED = "All 18 types covered"

/** What the grid's numbers and edges mean, behind the tab's "?" (wave 3 item 6: the intro sentence moved here). */
internal val OFFENSE_HELP = HelpTopic(
    "Offense",
    listOf(
        "Each tile is a defending type. The number is how many of your team are strong against it: they carry a super effective move.",
        "Red edge, first in the list: not covered, nobody carries one. Check mark: two or more do.",
        "A Pokémon with no moves yet counts by its own types until you pick moves.",
        "Tap a type to see each one's best move against it. For a red one you also get the best moves to change and the best swaps.",
    ),
    lesson = LESSON_IMPROVE,
)

/** The grid's tiles: the gaps first, then the rest in type order. */
internal fun gridOffense(part: OffensePart): List<OffenseTile> = part.types

/** An Offense tile's edge: open for a gap, solid when two or more hit it hard, else plain (one member: thin). */
internal fun offenseEdge(tile: OffenseTile): TileEdge = when {
    tile.gap -> TileEdge.OPEN
    tile.hard >= 2 -> TileEdge.SOLID
    else -> TileEdge.PLAIN
}

/** An Offense tile as the shared grid shows it: how many carry a super effective move for it ("2 strong"), its edge, and the words for TalkBack. */
internal fun offenseCell(tile: OffenseTile): GridCell = GridCell(tile.type, tile.hard, "strong", offenseEdge(tile), offenseWords(tile))

/** "3 of 6 hit it super effectively, 1 is a guess", for TalkBack. */
internal fun offenseWords(t: OffenseTile): String = "${t.type}: " +
    (if (t.gap) "nobody hits it super effectively" else "${t.hard} of ${t.hits.size} hit it super effectively") + if (t.guesses > 0) ", ${t.guesses} ${if (t.guesses == 1) "is a guess" else "are guesses"}" else ""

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
