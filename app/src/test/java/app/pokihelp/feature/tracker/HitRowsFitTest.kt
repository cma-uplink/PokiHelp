package app.pokihelp.feature.tracker

import app.pokihelp.boards.TrackerSample
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A move's name is read in full in the live calcs and in the pair pop-up, on the smallest phone with large text too. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class HitRowsFitTest {
    @get:Rule val compose = createComposeRule()

    private class Seen(val name: Float, val fit: HitFit, val full: Dp, val beside: Dp)

    @Test fun everyMoveNameFits() {
        val names = RealData.data.movesById.values.filter { it.category != "Status" }.map { it.name }
        val sizes = listOf(320 to 1.3f, 320 to 1f, 360 to 1f, 360 to 1.3f, 411 to 1f, 411 to 1.3f)
        val seen = HashMap<String, Seen>()
        compose.setContent {
            PokiHelpTheme {
                sizes.forEach { (w, scale) ->
                    CompositionLocalProvider(LocalDensity provides Density(2f, scale)) {
                        val page = w.dp - 32.dp
                        val name = widestDp(names, androidx.compose.material3.MaterialTheme.pokiType.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium))
                        // The widest numbers a hit can have, and the sprites or the type icon beside them.
                        listOf("calc" to CALC_SPRITES, "pair" to PAIR_SIDES - 32.dp).forEach { (row, beside) ->
                            seen["$row at $w, $scale"] = Seen(name, hitFit(names, listOf("188–222%"), listOf("1–2 hits", "4+ hits"), page - beside), page, beside)
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        assertTrue(seen.size == sizes.size * 2)
        seen.forEach { (where, s) ->
            val numbers = s.fit.range + s.fit.word + HIT_GAP
            if (s.fit.stacked) {
                // The pair's icon stands on the name's line, the calc's sprites on the line of the numbers.
                val nameRoom = if (where.startsWith("pair")) s.full - s.beside else s.full
                val numberRoom = if (where.startsWith("pair")) s.full else s.full - s.beside - HIT_GAP
                assertTrue("$where: the name needs ${s.name}", s.name.dp <= nameRoom)
                assertTrue("$where: the numbers need $numbers", numbers <= numberRoom)
            } else assertTrue("$where: ${s.name} beside $numbers", s.name.dp + numbers <= s.full - s.beside)
        }
        assertTrue(seen.getValue("calc at 320, 1.3").fit.stacked)
        assertFalse(seen.getValue("pair at 411, 1.0").fit.stacked)
    }

    /** Rows are 48dp for the finger, higher than drawn. On a phone of 360 by 740 the gaps give way, so the battle still needs no scroll. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun theBattleFitsWithoutAScroll() {
        compose.setContent { PokiHelpTheme { BattlePage(TrackerSample.data, TrackerSample.battle, TrackerSample.live, IdeasState.Closed, TrackerSample.usage, object : TrackerCalls {}, {}) } }
        compose.waitForIdle()
        val scroll = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes().map { it.config[SemanticsProperties.VerticalScrollAxisRange].maxValue() }
        assertTrue("$scroll", scroll.isNotEmpty() && scroll.all { it == 0f })
        val low = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().map { it.boundsInRoot }.sortedBy { it.top }.filter { it.height < 96f }
        assertTrue("lower than 48dp: $low", low.isEmpty())
    }
}
