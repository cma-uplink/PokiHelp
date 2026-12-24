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
import app.pokihelp.feature.teams.previewTeam
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.feature.teams.weakness.timesText

/** The 18 defending types and how many of the six hit each super effectively, the gaps first. [fixes]: the sheet with moves that would close the gaps, while its argument is true; null without the brain. */
@Composable
internal fun OffenseTab(part: OffensePart, updating: Boolean, fixes: (@Composable (open: Boolean, onClose: () -> Unit) -> Unit)? = null) {
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var fixing by rememberSaveable { mutableStateOf(false) }
    if (!part.attacks) {
        Muted(if (part.filled == 0) "Add Pokémon to see what your team hits hard." else "Pick attacking moves to see what your team hits hard.")
        return
    }
    UpdatingText(updating)
    Muted("How many of your team hit each type super effectively with a move they carry.")
    if (part.guessed.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        GuessTag()
        Text("${nameList(part.guessed)} ${if (part.guessed.size == 1) "has" else "have"} no moves yet and ${if (part.guessed.size == 1) "counts" else "count"} by type.", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    }
    fixes?.invoke(fixing) { fixing = false }
    val gaps = part.gaps
    val rows: @Composable (List<OffenseTile>) -> Unit = { tiles ->
        tiles.forEachIndexed { i, tile ->
            if (i > 0) PixelDivider()
            OffenseRow(tile) { opened = tile.type }
        }
    }
    if (gaps.isEmpty()) OffenseCard("Every type is hit hard", PixelIcons.check, MaterialTheme.pokiColors.success) { rows(part.types) }
    else {
        OffenseCard("Nothing super effective", PixelIcons.warn, MaterialTheme.colorScheme.error) {
            rows(gaps)
            if (fixes != null) PixelButton(
                "Find moves", { fixing = true }, Modifier.fillMaxWidth().padding(vertical = 6.dp),
                style = PixelButtonStyle.Secondary, icon = PixelIcons.search,
                spokenText = if (gaps.size == 1) "Moves that hit ${gaps[0].type} hard" else "Moves that hit these hard",
            )
        }
        if (gaps.size < part.types.size) OffenseCard("Hit hard", PixelIcons.check, MaterialTheme.pokiColors.success) { rows(part.types - gaps.toSet()) }
    }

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

/** One step of the six: a Pokémon that hits it hard for sure, one that is a guess from its types, or none. */
internal enum class Step { Hit, Guess, None }

/** Always [TEAM_SIZE] steps (Q44): the sure hits, then the guesses, then the empty ones. */
internal fun hitSteps(tile: OffenseTile): List<Step> =
    List(TEAM_SIZE) { i -> if (i < tile.hard - tile.guesses) Step.Hit else if (i < tile.hard) Step.Guess else Step.None }

/** A card with its glyph and title; [content] holds the rows. */
@Composable
private fun OffenseCard(title: String, icon: ImageVector, tint: Color, content: @Composable ColumnScope.() -> Unit) =
    PixelCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), contentGap = 0.dp) {
        Row(Modifier.heightIn(min = 44.dp).semantics(mergeDescendants = true) { heading() }, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(icon, null, tint = tint)
            Text(title, style = MaterialTheme.pokiType.cardTitle)
        }
        content()
    }

/** A type, its six steps and how many hit it; a row opens the six. */
@Composable
private fun OffenseRow(tile: OffenseTile, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clearAndSetSemantics { contentDescription = offenseWords(tile); role = Role.Button; onClick("Show the team") { onOpen(); true } }
            .pixelClickable(role = Role.Button, onClick = onOpen),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(104.dp)) { TypeChip(tile.type) }
        Box(Modifier.weight(1f)) { HitPips(tile) }
        Text(
            "${tile.hard}", Modifier.widthIn(min = 20.dp), style = MaterialTheme.pokiType.numberDense.copy(fontWeight = if (tile.gap) FontWeight.Bold else FontWeight.Medium),
            color = if (tile.gap) c.error else c.onSurface, textAlign = TextAlign.End, maxLines = 1, softWrap = false,
        )
    }
}

private val STEP = 12.dp

/** Six steps, one per team slot: filled for a hit, dashed for a guess, empty for the rest. */
@Composable
private fun HitPips(tile: OffenseTile) = Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
    val x = MaterialTheme.pokiColors
    val edge = MaterialTheme.colorScheme.outline
    hitSteps(tile).forEach { step ->
        Box(
            Modifier.size(STEP).background(if (step == Step.Hit) x.value else x.track).pixelBorder(1.dp, edge, PixelShapes.c2).then(
                if (step == Step.Guess) Modifier.drawBehind {
                    val inset = 1.dp.toPx() + 0.5.dp.toPx()
                    drawRect(
                        x.value, topLeft = Offset(inset, inset), size = Size(size.width - 2 * inset, size.height - 2 * inset),
                        style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()))),
                    )
                } else Modifier,
            ),
        )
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
