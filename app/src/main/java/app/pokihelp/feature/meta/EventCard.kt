package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType

internal const val TOP_ROWS = 4

/** The six team sprites' size and gap in dp, and whether they wrap to a second line when even the small ones do not fit. */
internal data class TourSprites(val size: Int, val gap: Int, val wrap: Boolean)

/** What the sprites get in a card [innerDp] wide: less the placing (28 sp), record (44 sp), three 4dp gaps and the copy button's 36dp. */
internal fun tourSpriteRoom(innerDp: Float, fontScale: Float): Float = innerDp - 72 * fontScale - 48

/** 34dp sprites (6 x 34 + 5 x 5 = 229dp), then 28dp (6 x 28 + 5 x 3 = 183dp), then 28dp wrapped (Q98). */
internal fun tourSprites(roomDp: Float): TourSprites = when {
    roomDp >= 229 -> TourSprites(34, 5, false)
    roomDp >= 183 -> TourSprites(28, 3, false)
    else -> TourSprites(28, 3, true)
}

/** The long label when it fits [roomPx] (measured by [widthPx] in the button's own style), else the short one. */
internal fun eventButtonLabel(long: String, short: String, roomPx: Int, widthPx: (String) -> Int): String = if (widthPx(long) <= roomPx) long else short

/** One team of an event (frame 52): placing, record, the six sprites (one tap opens the tournament) and the copy button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TourTeamLine(
    t: Tournament, team: TourTeam, data: GameData, sprites: TourSprites, onOpen: () -> Unit, onCopy: () -> Unit, copyEnabled: Boolean,
) {
    val tt = MaterialTheme.pokiType
    val density = LocalDensity.current
    val mons = teamSpecies(team, data)
    val spoken = teamSpoken(team, data)
    val gap = sprites.gap.dp
    val art: @Composable () -> Unit = {
        mons.forEach { (sp, _) -> SpriteSlot(sp.spriteId, sp.types.first(), sprites.size.dp, contentDescription = null) }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).pixelClickable(onClickLabel = "Open ${t.name}", role = Role.Button, onClick = onOpen)
                .clearAndSetSemantics { contentDescription = spoken },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(ordinal(team.placing), Modifier.width(with(density) { 28.sp.toDp() }), style = tt.body, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            Text(
                recordText(team), Modifier.width(with(density) { 44.sp.toDp() }), style = tt.numberDense, fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false,
            )
            if (sprites.wrap) FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) { art() }
            else Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) { art() }
        }
        // The 48dp target reaches into the card padding; the line only gives it 36dp.
        Box(Modifier.width(36.dp), contentAlignment = Alignment.Center) {
            PixelIconButton(PixelIcons.copy, copySpoken(t, team), onCopy, Modifier.requiredSize(48.dp), enabled = copyEnabled, boxed = false, feedback = null) // the result bar blips
        }
    }
}

/** A tournament as one card (frames 52, 133): name and line, the top 4 (or all) teams, then "Show all" and the one main action, "Open". */
@Composable
internal fun MetaEventCard(t: Tournament, data: GameData, writing: Boolean, onCopy: (TourTeam) -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    var all by rememberSaveable(t.id) { mutableStateOf(false) }
    val teams = remember(t, data) { shownTeams(t, data) } // only teams that copy whole (usableMetaTeam)
    val fontScale = LocalDensity.current.fontScale
    val density = LocalDensity.current
    MetaBox(modifier, vertical = 4.dp) {
        Text(t.name, Modifier.padding(top = 6.dp).realName(t.name), style = MaterialTheme.pokiType.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Body(tournamentLine(t))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val sprites = tourSprites(tourSpriteRoom(maxWidth.value, fontScale))
            val shown = if (all) teams else teams.take(TOP_ROWS)
            Column {
                shown.forEachIndexed { i, team ->
                    TourTeamLine(t, team, data, sprites, onOpen, { onCopy(team) }, copyEnabled = !writing)
                    if (i < shown.lastIndex) PixelDivider()
                }
            }
        }
        hiddenTeamsNote(t.teams.size - teams.size)?.let { Body(it) }
        // Equal weights and one explicit minimum height: no intrinsic measuring (PixelButton holds a BoxWithConstraints).
        BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            val measurer = rememberTextMeasurer()
            val labelStyle = MaterialTheme.pokiType.label
            val count = if (teams.size > TOP_ROWS) 2 else 1
            // Room for the words in one button: its share of the row less the tile's side padding (14 dp each, the wider case).
            val roomPx = with(density) { ((maxWidth - 8.dp * (count - 1)) / count - 28.dp).roundToPx() }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (count == 2) {
                    val label = eventButtonLabel(if (all) "Show top 4" else "Show all ${teams.size}", if (all) "Top 4" else "All ${teams.size}", roomPx) {
                        measurer.measure(it, labelStyle.forLabel(it), softWrap = false, maxLines = 1).size.width
                    }
                    PixelButton(label, { all = !all }, Modifier.weight(1f).heightIn(min = 48.dp), style = PixelButtonStyle.Secondary)
                }
                PixelButton("Open", onOpen, Modifier.weight(1f).heightIn(min = 48.dp), style = PixelButtonStyle.Primary, spokenText = "Open ${t.name}")
            }
        }
    }
}
