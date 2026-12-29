package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat

/** What the list says when no other single change beats the current setup. */
const val OTHER_WAYS_NONE = "No other single change does better"

/**
 * Reverse's Other ways, open: one change per row with the build it then needs and what it costs, and its Use. The whole row is read once.
 * With nothing to show, one short line; [ways] null: nothing to try for this hit.
 */
@Composable
internal fun OtherWaysRows(ways: OtherWays?, base: Stats, maxSpPerStat: Int, onUse: (OtherWay) -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    var all by rememberSaveable(ways) { mutableStateOf(false) }
    if (ways == null || ways.rows.isEmpty()) {
        Text(ways?.nearMiss ?: OTHER_WAYS_NONE, Modifier.padding(vertical = 15.dp), style = t.body, color = soft)
        return
    }
    shownWays(ways.rows, all).forEachIndexed { i, way ->
        if (i > 0) PixelDivider()
        UseRow(way.change.label, "Use ${way.change.label}", { onUse(way) }) {
            Text(wayPlanLine(way, ways, base, maxSpPerStat), style = t.caption, color = soft)
        }
    }
    showAllLabel(ways.rows)?.let { label -> TextLink(if (all) "Show fewer" else label, { all = !all }, atEnd = false) }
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

@Composable
private fun OtherWaysRowsPreview(ways: OtherWays, base: Stats, max: Int, onUse: (OtherWay) -> Unit, modifier: Modifier) = Column(modifier) { OtherWaysRows(ways, base, max, onUse) }

@Preview(showBackground = true, widthDp = 360) @Composable private fun OtherWaysLight() = PokiHelpTheme(darkTheme = false) {
    Surface { OtherWaysRowsPreview(previewOtherWays(), PreviewGarchomp, 32, {}, Modifier.padding(16.dp)) }
}

@Preview(showBackground = true, widthDp = 360, backgroundColor = 0xFF1B1B1F) @Composable private fun OtherWaysDark() = PokiHelpTheme(darkTheme = true) {
    Surface { OtherWaysRowsPreview(previewOtherWays(), PreviewGarchomp, 32, {}, Modifier.padding(16.dp)) }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun OtherWaysSurviveLight() = PokiHelpTheme(darkTheme = false) {
    Surface { OtherWaysRowsPreview(previewSurviveWays(), PreviewIncineroar, 32, {}, Modifier.padding(16.dp)) }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, backgroundColor = 0xFF1B1B1F) @Composable private fun OtherWaysSurviveDark() = PokiHelpTheme(darkTheme = true) {
    Surface { OtherWaysRowsPreview(previewSurviveWays(), PreviewIncineroar, 32, {}, Modifier.padding(16.dp)) }
}
