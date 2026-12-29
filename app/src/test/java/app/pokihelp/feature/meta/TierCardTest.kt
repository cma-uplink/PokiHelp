package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.CardSpec
import app.pokihelp.feature.teams.share.CardText
import app.pokihelp.feature.teams.share.assertPageHolds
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

    @Test fun everySpriteSitsInItsRowOnThePage() {
        val input = tierCardInput(tiers(70), "Doubles · updated 22 Dec 2026", "$BATTLE_DATA_CREDIT · championsbattledata.com", dark = false)
        val l = tierCardLayout(input, measure)
        assertEquals(listOf("S", "A", "B", "C", "D"), input.tiers.map { it.name })
        assertEquals(input.members.size, l.sprites.size)
        assertEquals(input.members.size, l.ops.filterIsInstance<CardOp.Sprite>().size)
        assertTrue(l.sprites.all { s -> l.rows.any { it.contains(s) } })
        assertTrue(l.rows.all { it.right <= CardSpec.WIDTH - CardSpec.EDGE })
        for (i in l.rows.indices) for (j in i + 1 until l.rows.size) assertTrue(!l.rows[i].overlaps(l.rows[j]))
        assertPageHolds(l, measure)
        // No two sprites overlap.
        for (i in l.sprites.indices) for (j in i + 1 until l.sprites.size) assertTrue(!l.sprites[i].overlaps(l.sprites[j]))
    }

    @Test fun aLongListGetsSmallerSpritesAndStillEndsAboveTheFoot() {
        val sides = listOf(20, 70).map { n -> tierCardLayout(tierCardInput(tiers(n), "Doubles", "From 1,000 battles", dark = false), measure) }
        assertEquals(listOf(32, 24), sides.map { it.sprites[0].w / CardSpec.U })
        for (l in sides) {
            val foot = l.lines.first { it.text == CardSpec.FOOTER }.y
            assertTrue(l.rows.all { it.bottom < foot })
        }
    }

    /** Every tier far too long for the page: each shows fewer and says how many more there are, and nothing runs into the foot. */
    @Test fun aListThatNeverFitsSaysHowManyMore() {
        val tiers = listOf("S", "A", "B", "C", "D").map { TierCardTier(it, List(60) { TierCardMember("garchomp", "Dragon") }) }
        val input = TierCardInput("Doubles", tiers, "$BATTLE_DATA_CREDIT · championsbattledata.com", dark = false)
        val l = tierCardLayout(input, measure)
        assertPageHolds(l, measure)
        assertTrue(l.rows.last().bottom < l.lines.first { it.text == CardSpec.FOOTER }.y)
        val each = l.sprites.size / 5
        assertTrue(each in 5 until 60)
        assertEquals(5, l.lines.count { it.text == moreText(60 - each) })
        // Each picture still belongs to its own tier's Pokémon.
        assertEquals((0 until 5).flatMap { t -> List(each) { t * 60 + it } }, l.ops.filterIsInstance<CardOp.Sprite>().map { it.member })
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
        val footer = l.lines.filter { it.style == CardText.Cap }.joinToString(" ") { it.text }
        assertTrue(footer, BATTLE_DATA_CREDIT in footer)
        assertTrue(l.lines.any { it.text == TIER_CARD_TITLE })
    }

    @Test fun aSmogonCardNamesItsSourceAndBattles() {
        val s = buildMetaState(data, usageFile(doubles = format(mon("garchomp", 1, 0.3)).copy(battles = 1_000)), null, true)
        assertEquals("Doubles · Smogon · M-D · Nov 2026", tierCardSubLine(s))
        assertEquals("From 1,000 battles · Nov 2026", tierCardSource(s))
    }

    @Test fun noTiersStillMakesACard() {
        val l = tierCardLayout(tierCardInput(emptyList(), "Doubles", "", false), measure)
        assertTrue(l.sprites.isEmpty() && l.lines.any { it.text == CardSpec.FOOTER })
    }
}
