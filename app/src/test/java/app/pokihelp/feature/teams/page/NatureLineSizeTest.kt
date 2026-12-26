package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.inChampions
import app.pokihelp.feature.teams.PICKER_NATURES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NatureLineSizeTest {
    private companion object { const val K = 0.6f * 1.3f * 2.75f } // px per sp per character at 1.3x text on a 2.75x screen
    /** A monospace face (numberDense): each character is 0.6 em wide. */
    private fun fitsIn(widthPx: Float) = { text: String, sp: Float -> text.length * sp * K <= widthPx }

    private val data = RealData.data
    private fun lines(current: Nature, base: Stats): List<String> =
        PICKER_NATURES.filter { it != current && it.inChampions }
            .map { natureDeltas(base, Stats.ZERO, current, it, data.rules.maxSpPerStat).joinToString(" · ", transform = ::deltaText) }
            .filter { it.isNotEmpty() }

    @Test fun everyRowGetsTheSizeTheLongestNeeds() {
        val texts = lines(Nature.JOLLY, data.speciesById.getValue("garchomp").baseStats)
        val longest = texts.maxBy { it.length }
        val shortest = texts.minBy { it.length }
        assertTrue(shortest.length < longest.length)
        val width = longest.length * 12.5f * K // the longest fits at 12.5, not at 13
        val size = commonLineSize(texts, 13f, 12f, fits = fitsIn(width))
        assertEquals(12.5f, size)
        assertTrue(texts.all { fitsIn(width)(it, size) })
        // A short row on its own would stay at 13; in the list it gets the shared size too.
        assertEquals(13f, commonLineSize(listOf(shortest), 13f, 12f, fits = fitsIn(width)))
    }

    @Test fun aLongRowShrinksEveryRowTheSame() {
        val texts = listOf("Atk 99 → 110", "SpD 130 → 143 · SpA 130 → 117")
        val width = "Atk 99 → 110".length * 13f * K // the short one fits at 13, the long one does not
        val size = commonLineSize(texts, 13f, 12f, fits = fitsIn(width))
        assertEquals(12f, size) // one size for both rows: the floor, where the long one ends in an ellipsis
        assertEquals(13f, commonLineSize(texts.take(1), 13f, 12f, fits = fitsIn(width)))
    }

    @Test fun stepsAreHalfPoints() {
        val texts = listOf("x".repeat(10))
        val size = commonLineSize(texts, 13f, 10f) { t, sp -> t.length * sp <= 121f }
        assertEquals(12f, size)
    }
}
