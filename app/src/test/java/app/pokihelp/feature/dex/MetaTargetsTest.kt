package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.ShownUsage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 3 item 21: the Matchups tab's "It hits" view, the meta Pokémon this one hits super-effectively, and the switch's default. */
class MetaTargetsTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)

    /** A Smogon list the page shows (not live), so the Usage tab and the targets read the same sets. */
    private fun meta(vararg mons: app.pokihelp.core.data.meta.UsageMon): DetailMeta {
        val f = format(*mons)
        return DetailMeta(usage = usageFile(doubles = f), shown = ShownUsage(f, live = false, updated = null))
    }

    private fun targets(meta: DetailMeta, id: String = "garchomp") = metaTargets(meta, sp(id), data, usageView(meta, sp(id), data))!!

    @Test fun theSwitchOpensOnItHits() {
        assertEquals(0, META_VIEW_IT_HITS)
        assertEquals(listOf("It hits", "Hits it"), META_VIEWS)
        assertEquals("It hits", META_VIEWS[META_VIEW_IT_HITS])
        assertEquals("Top meta targets", metaSectionTitle(META_VIEW_IT_HITS))
        assertEquals("Top meta attackers", metaSectionTitle(1))
        assertTrue(metaTargetsHelp("Garchomp", "Smogon").lines.last().contains("Smogon"))
    }

    @Test fun ownTypesOnlyWithoutSetNumbersAndImmunitiesHold() {
        // No sets for Garchomp: Dragon and Ground only. Rotom-Wash's Levitate (its only ability) stops Ground; Charizard and
        // Gyarados fly over it; Kingambit and Incineroar take Ground ×2; Dragonite takes Dragon ×2.
        val m = meta(
            mon("rotomwash", 1, 0.5), mon("charizard", 2, 0.4), mon("kingambit", 3, 0.3), mon("gyarados", 4, 0.3),
            mon("incineroar", 5, 0.3), mon("dragonite", 6, 0.2), mon("garchomp", 7, 0.2),
        )
        val t = targets(m)
        assertEquals(listOf("kingambit", "incineroar", "dragonite"), t.list.map { it.id })
        assertEquals(listOf(MetaHit("Ground")), t.list.first().hits)
        assertEquals(listOf(MetaHit("Dragon")), t.list.last().hits)
        assertEquals(6, t.list.last().rank)
    }

    @Test fun setMovesAtAQuarterOrMoreAddTheirTypes() {
        val chomp = mon(
            "garchomp", 7, 0.2,
            moves = listOf(Share("earthquake", 0.9), Share("rockslide", 0.5), Share("dragonclaw", 0.6), Share("stoneedge", 0.2), Share("swordsdance", 0.7)),
        )
        val m = meta(mon("rotomwash", 1, 0.5), mon("charizard", 2, 0.4), mon("kingambit", 3, 0.3), chomp)
        val hits = usualHits(sp("garchomp"), usageView(m, sp("garchomp"), data), data)
        // Own types carry the set move of that type; Rock Slide (50%) adds Rock; Stone Edge (20%) and Swords Dance (status) don't.
        assertEquals(listOf(MetaHit("Dragon", "Dragon Claw"), MetaHit("Ground", "Earthquake"), MetaHit("Rock", "Rock Slide")), hits)
        val t = targets(m)
        // Charizard is immune to Ground but Rock Slide hits it ×4; Rotom-Wash still Levitates and takes Rock ×1.
        assertEquals(listOf("charizard", "kingambit"), t.list.map { it.id })
        assertEquals(listOf(MetaHit("Rock", "Rock Slide")), t.list.first().hits)
    }

    @Test fun theTargetsUsualAbilityCounts() {
        // Kingambit's usual ability here (made up for the test) is Levitate: Ground no longer hits it, so it drops out.
        val m = meta(mon("kingambit", 1, 0.3, abilities = listOf(Share("levitate", 0.7), Share("defiant", 0.3))), mon("incineroar", 2, 0.3))
        assertEquals(listOf("incineroar"), targets(m).list.map { it.id })
        // The same rule as everywhere else: Water Absorb, Storm Drain, Flash Fire, Volt Absorb, Lightning Rod, Motor Drive, Sap Sipper.
        val chart = data.typeChart
        assertEquals(0.0, hitFactor(chart, sp("incineroar"), "Water", "waterabsorb"), 0.0)
        assertEquals(0.0, hitFactor(chart, sp("incineroar"), "Water", "stormdrain"), 0.0)
        assertEquals(0.0, hitFactor(chart, sp("kingambit"), "Fire", "flashfire"), 0.0)
        assertEquals(0.0, hitFactor(chart, sp("gyarados"), "Electric", "voltabsorb"), 0.0)
        assertEquals(0.0, hitFactor(chart, sp("gyarados"), "Electric", "lightningrod"), 0.0)
        assertEquals(0.0, hitFactor(chart, sp("gyarados"), "Electric", "motordrive"), 0.0)
        assertEquals(0.0, hitFactor(chart, sp("rotomwash"), "Grass", "sapsipper"), 0.0)
        assertEquals(4.0, hitFactor(chart, sp("gyarados"), "Electric", "intimidate"), 0.0)
        // No usual ability known: only an ability every form of it has counts (Rotom-Wash: Levitate).
        assertEquals(0.0, hitFactor(chart, sp("rotomwash"), "Ground", null), 0.0)
        assertEquals(2.0, hitFactor(chart, sp("kingambit"), "Ground", null), 0.0)
    }

    @Test fun noTargetsAndNoList() {
        // Dragonite's Dragon and Flying hit none of these for ×2 or more.
        val t = targets(meta(mon("kingambit", 1, 0.3), mon("corviknight", 2, 0.3), mon("dragonite", 3, 0.2)), "dragonite")
        assertTrue(t.list.isEmpty())
        assertEquals("Doesn't hit any top meta Pokémon super-effectively", NO_META_TARGETS)
        assertNull(metaTargets(DetailMeta(), sp("garchomp"), data, null))
    }
}
