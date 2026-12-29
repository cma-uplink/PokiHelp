package app.pokihelp.feature.prep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.teams.battleSpecies

/** Columns of the threat grid: 3 when three tiles (the longest word + 50dp for padding, sprite and gaps) fit the width, else 2. */
internal fun threatGridColumns(availableDp: Float, longestWordDp: Float, gapDp: Float = 6f): Int {
    val need = longestWordDp + 50f // 6 + 32 sprite + 6 + 6
    return if (3 * need + 2 * gapDp <= availableDp) 3 else 2
}

/** The top threats as sprite tiles, three or two to a row; the picked one is the selection ink with its notch (A1). Outspeed adds each one's Speed under its name. */
@Composable
internal fun ThreatGrid(data: GameData, threats: List<ThreatSet>, selected: String?, speed: ((ThreatSet) -> Int?)?, onPick: (String) -> Unit) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    val tileStyle = t.caption.copy(fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Labels wrap at spaces only, so the longest single word sets how many tiles fit.
        val longest = remember(threats, tileStyle, density) {
            threats.maxOfOrNull { th ->
                th.label.split(' ').maxOf { w -> with(density) { measurer.measure(w, tileStyle, softWrap = false, maxLines = 1).size.width.toDp().value } }
            } ?: 0f
        }
        val cols = threatGridColumns(maxWidth.value, longest)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            threats.chunked(cols).forEach { rowThreats ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowThreats.forEach { th ->
                        val on = th.mon.id == selected
                        val sp = speed?.invoke(th)
                        val species = battleSpecies(data, th.slot)
                        PixelSurface(
                            Modifier.weight(1f).semantics { this.selected = on; contentDescription = if (sp != null) "${th.label} $sp" else th.label },
                            shape = PixelShapes.c4, color = if (on) pick.fill else MaterialTheme.pokiColors.raisedFill,
                            contentColor = if (on) pick.content else c.onSurface, shadow = 2.dp, onClick = { onPick(th.mon.id) },
                            role = Role.RadioButton, tileHeight = 48.dp,
                        ) {
                            Row(
                                Modifier.align(Alignment.CenterStart).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PixelSurface(Modifier.size(32.dp), shape = PixelShapes.c2, color = MaterialTheme.pokiColors.tileFill, role = null) {
                                    if (species != null) SpriteSlot(species.spriteId, species.types.first(), 32.dp, contentDescription = null)
                                }
                                Column(Modifier.weight(1f)) {
                                    // A single long word stays whole: it shrinks to the floor, then ends in an ellipsis.
                                    if (' ' in th.label) Text(th.label, style = tileStyle) else FitText(th.label, tileStyle)
                                    if (sp != null) Text(sp.toString(), style = t.numberDense, color = if (on) pick.content else c.onSurfaceVariant)
                                }
                            }
                            if (on) SelectedNotch(pick.notch)
                        }
                    }
                    repeat(cols - rowThreats.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
