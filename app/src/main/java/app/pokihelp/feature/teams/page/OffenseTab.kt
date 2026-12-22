package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
        PixelIcon(PixelIcons.info, null)
        Text("Guess: ${nameList(part.guessed)} ${if (part.guessed.size == 1) "has" else "have"} no moves yet and ${if (part.guessed.size == 1) "counts" else "count"} by type.", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    }
    fixes?.invoke(fixing) { fixing = false }
    val gaps = part.gaps
    val grid: @Composable (List<OffenseTile>) -> Unit = { tiles ->
        TileGrid(tiles, { it.type }, ::offenseWords, { opened = it.type }) { HitPips(it) }
    }
    if (gaps.isEmpty()) TileSection("Every type is hit hard", PixelIcons.check) { grid(part.types) }
    else {
        TileSection("Nothing super effective", PixelIcons.warn) {
            grid(gaps)
            if (fixes != null) PixelButton(
                "Find moves", { fixing = true }, Modifier.fillMaxWidth(),
                style = PixelButtonStyle.Secondary, icon = PixelIcons.search,
                spokenText = if (gaps.size == 1) "Moves that hit ${gaps[0].type} hard" else "Moves that hit these hard",
            )
        }
        if (gaps.size < part.types.size) TileSection("Hit hard", PixelIcons.check) { grid(part.types - gaps.toSet()) }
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

/** The number, then one block per team slot: filled for a hit, an outline for a guess, faint for the rest. */
@Composable
private fun HitPips(tile: OffenseTile) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
) {
    val x = MaterialTheme.pokiColors
    val c = MaterialTheme.colorScheme
    Text("${tile.hard}", style = MaterialTheme.pokiType.numberDense, color = if (tile.gap) c.error else c.onSurface)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        val sure = tile.hard - tile.guesses
        repeat(TEAM_SIZE) { i ->
            Box(
                Modifier.size(9.dp).then(
                    when {
                        i < sure -> Modifier.background(x.success)
                        i < tile.hard -> Modifier.pixelBorder(2.dp, x.success, PixelShapes.c2)
                        else -> Modifier.background(c.surfaceContainerHighest)
                    },
                ),
            )
        }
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
