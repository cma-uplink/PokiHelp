package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.CardText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wisp idea 9's "Share tiers" card: pure layout, measured with a fixed-width face. */
class TierCardTest {
    private val data = RealData.data
    private val measure = { t: String, style: CardText -> t.length * style.px * 0.6f }
    private val ids = data.species.filter { it.types.isNotEmpty() }.map { it.id }.take(70)

    private fun tiers(n: Int): List<Tier> {
        val f = format(*ids.take(n).mapIndexed { i, id -> mon(id, i + 1, 0.0, null) }.toTypedArray()).copy(rankOnly = true)
        return tiersByRank(usageRows(f, data))
    }

    @Test fun everySpriteSitsInsideItsPanelAndTheCard() {
        val input = tierCardInput(tiers(70), "Doubles · updated 22 Dec 2026", "$BATTLE_DATA_CREDIT · championsbattledata.com", dark = false)
        val l = tierCardLayout(input, measure)
        assertEquals(listOf("S", "A", "B", "C", "D"), input.tiers.map { it.name })
        assertEquals(input.members.size, l.sprites.size)
        assertEquals(input.members.size, l.ops.filterIsInstance<CardOp.Sprite>().size)
        assertTrue(l.sprites.all { s -> l.panels.any { it.contains(s) } })
        assertTrue(l.panels.all { it.right <= l.width && it.bottom < l.height })
        // No two sprites overlap.
        for (i in l.sprites.indices) for (j in i + 1 until l.sprites.size) assertTrue(!l.sprites[i].overlaps(l.sprites[j]))
    }

    @Test fun tierDIsCappedWithAMoreLine() {
        val input = tierCardInput(tiers(70), "Doubles", "", dark = true)
        val d = input.tiers.last()
        assertEquals(TIER_CARD_D_MAX, d.members.size)
        assertEquals(20 - TIER_CARD_D_MAX, d.more)
        assertTrue(tierCardLayout(input, measure).lines.any { it.text == moreText(20 - TIER_CARD_D_MAX) })
    }

    @Test fun theLiveCreditIsOnTheCardInFull() {
        val shown = ShownUsage(format(mon("garchomp", 1, 0.0, null)).copy(rankOnly = true), live = true, updated = "2026-12-22")
        val s = buildMetaState(data, usageFile(), null, true, shown)
        assertEquals("Doubles · updated 22 Dec 2026", tierCardSubLine(s))
        val l = tierCardLayout(tierCardInput(tiersByRank(s.live!!.rows), tierCardSubLine(s), tierCardSource(s), false), measure)
        val footer = l.lines.filter { it.style == CardText.Label }.joinToString(" ") { it.text }
        assertTrue(footer, BATTLE_DATA_CREDIT in footer)
        assertTrue(l.lines.any { it.text == TIERS_HEADING })
    }

    @Test fun aSmogonCardNamesItsSourceAndBattles() {
        val s = buildMetaState(data, usageFile(doubles = format(mon("garchomp", 1, 0.3)).copy(battles = 1_000)), null, true)
        assertEquals("Doubles · Smogon · M-D · Nov 2026", tierCardSubLine(s))
        assertEquals("From 1,000 battles · Nov 2026", tierCardSource(s))
    }

    @Test fun noTiersStillMakesACard() {
        val l = tierCardLayout(tierCardInput(emptyList(), "Doubles", "", false), measure)
        assertTrue(l.height > 0 && l.sprites.isEmpty())
    }
}
