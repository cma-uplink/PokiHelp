package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat

/**
 * Reverse's Other ways (spec 2026-12-22), under the answer. Each row is two lines that never wrap: the change with its Use, then
 * the plan line and note across the card's width. Too long for the line, the text shrinks to the caption size, then ends in "…";
 * the whole row is the label's content description, read once; Use says only "Use" and the change. With nothing to show, one
 * short line keeps the card's place, as [OtherWaysPending] does while the sweep runs, so the controls below never jump.
 */
@Composable
internal fun OtherWaysCard(ways: OtherWays, base: Stats, maxSpPerStat: Int, onUse: (OtherWay) -> Unit, modifier: Modifier = Modifier) {
    if (ways.rows.isEmpty() && ways.nearMiss == null) {
        OneLineCard(OTHER_WAYS_NONE, modifier)
        return
    }
    var all by rememberSaveable(ways) { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SectionCard("Other ways", modifier) {
        Text("One change each; everything else stays as set.", style = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.Normal), color = muted)
        ways.nearMiss?.let { Text(it, style = MaterialTheme.pokiType.body) }
        shownWays(ways.rows, all).forEach { way ->
            PixelDivider()
            val parts = wayRowParts(ways, way, base, maxSpPerStat)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FitLine(parts.label, MaterialTheme.pokiType.cardTitle, Modifier.weight(1f).clearAndSetSemantics { contentDescription = parts.description })
                    // No disabledReason: it would make the button a full-width column (see wayRowParts).
                    PixelButton("Use", { onUse(way) }, style = PixelButtonStyle.Secondary, maxLines = 1, spokenText = parts.useSpoken, enabled = parts.useEnabled)
                }
                // Already read out with the change above.
                FitLine(parts.plan, MaterialTheme.pokiType.body, Modifier.fillMaxWidth().clearAndSetSemantics {}, muted)
                parts.offNote?.let { FitLine(it, MaterialTheme.pokiType.body, Modifier.fillMaxWidth().clearAndSetSemantics {}, muted) }
            }
        }
        showAllLabel(ways.rows)?.let { label ->
            PixelButton(if (all) "Show fewer" else label, { all = !all }, Modifier.padding(top = 4.dp), style = PixelButtonStyle.Secondary, maxLines = 1)
        }
    }
}

/** What the card says when no other single change beats the current setup. */
const val OTHER_WAYS_NONE = "No other single change does better"

/** What the card says while the sweep runs. */
const val OTHER_WAYS_PENDING = "Checking other ways…"

/** The card's place while the sweep runs: the title and one line, the same height as [OTHER_WAYS_NONE]. */
@Composable
internal fun OtherWaysPending(modifier: Modifier = Modifier) = OneLineCard(OTHER_WAYS_PENDING, modifier)

@Composable
private fun OneLineCard(text: String, modifier: Modifier) {
    SectionCard("Other ways", modifier) {
        FitLine(text, MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One line of [style] that shrinks in half-sp steps to the caption size, then ends in "…". */
@Composable
private fun FitLine(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val min = MaterialTheme.pokiType.caption.fontSize
    BasicText(
        text, modifier, style = style.copy(color = if (color == Color.Unspecified) LocalContentColor.current else color),
        overflow = TextOverflow.Ellipsis, maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = min, maxFontSize = maxOf(min.value, style.fontSize.value).sp, stepSize = 0.5.sp),
    )
}

/** Garchomp's KO rows as the preview shows them: five plus "Show all (7)". */
internal fun previewOtherWays(): OtherWays {
    fun row(change: WayChange, atk: Int, nature: Nature = Nature.ADAMANT) =
        OtherWay(change, SpPlan(nature, Stats(2, atk, 0, 0, 0, 32)), atk, wayNote(change))
    val rows = listOf(
        row(WayChange.HeldItem("choiceband", "Choice Band"), 4),
        row(WayChange.Setup("swordsdance", "Swords Dance", Stat.ATK, 2), 0),
        row(WayChange.HeldItem("lifeorb", "Life Orb"), 20),
        row(WayChange.HeldItem("softsand", "Soft Sand"), 26),
        row(WayChange.HeldItem("expertbelt", "Expert Belt"), 28),
        row(WayChange.HeldItem("muscleband", "Muscle Band"), 30),
        row(WayChange.HeldItem("normalgem", "Normal Gem"), 31),
    ).sortedWith(WAY_ORDER)
    return OtherWays(CalcSide.ATTACKER, ReverseGoal.KO, Stat.ATK, rows, nearMiss = null)
}

private val PreviewGarchomp = Stats(108, 130, 95, 80, 85, 102)

/** Incineroar's Survive rows, with a defender setup row whose Use is off. */
internal fun previewSurviveWays(): OtherWays {
    fun row(change: WayChange, sp: Stats, nature: Nature = Nature.IMPISH) = OtherWay(change, SpPlan(nature, sp), sp.hp + sp.def, wayNote(change))
    val rows = listOf(
        row(WayChange.HeldItem("airballoon", "Air Balloon"), Stats.ZERO),
        row(WayChange.Setup("bulkup", "Bulk Up", Stat.DEF, 1), Stats(4, 0, 6, 0, 0, 0)),
        row(WayChange.HeldItem("shucaberry", "Shuca Berry"), Stats(20, 0, 11, 0, 0, 0)),
    )
    return OtherWays(CalcSide.DEFENDER, ReverseGoal.SURVIVE, Stat.DEF, rows, nearMiss = null)
}

private val PreviewIncineroar = Stats(95, 115, 90, 80, 90, 60)

@Preview(showBackground = true, widthDp = 360) @Composable private fun OtherWaysLight() = PokiHelpTheme(darkTheme = false) {
    Surface { OtherWaysCard(previewOtherWays(), PreviewGarchomp, 32, {}, Modifier.padding(16.dp)) }
}

@Preview(showBackground = true, widthDp = 360, backgroundColor = 0xFF1B1B1F) @Composable private fun OtherWaysDark() = PokiHelpTheme(darkTheme = true) {
    Surface { OtherWaysCard(previewOtherWays(), PreviewGarchomp, 32, {}, Modifier.padding(16.dp)) }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun OtherWaysSurviveLight() = PokiHelpTheme(darkTheme = false) {
    Surface { OtherWaysCard(previewSurviveWays(), PreviewIncineroar, 32, {}, Modifier.padding(16.dp)) }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, backgroundColor = 0xFF1B1B1F) @Composable private fun OtherWaysSurviveDark() = PokiHelpTheme(darkTheme = true) {
    Surface { OtherWaysCard(previewSurviveWays(), PreviewIncineroar, 32, {}, Modifier.padding(16.dp)) }
}
