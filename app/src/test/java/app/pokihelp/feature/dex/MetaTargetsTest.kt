package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.UsageMon
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 3 item 21: the Matchups tab's "Strong against" view, the meta Pokémon this one is super effective against, and the switch's default. */
class MetaTargetsTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)

    /** A Smogon list the page shows (not live), so the Usage tab and the targets read the same sets. */
    private fun meta(vararg mons: app.pokihelp.core.data.meta.UsageMon): DetailMeta {
        val f = format(*mons)
        return DetailMeta(usage = usageFile(doubles = f), shown = ShownUsage(f, live = false, updated = null))
    }

    private fun targets(meta: DetailMeta, id: String = "garchomp") = metaTargets(meta, sp(id), data, usageView(meta, sp(id), data))!!

    @Test fun theSwitchOpensOnStrongAgainst() {
        assertEquals(0, META_VIEW_STRONG_AGAINST)
        assertEquals(listOf("Strong against", "Threatened by"), META_VIEWS)
        assertEquals("Strong against", META_VIEWS[META_VIEW_STRONG_AGAINST])
        assertEquals("Top meta Pokémon", META_SECTION_TITLE)
        val target = MetaTarget("rillaboom", "Rillaboom", "rillaboom", "Grass", 1, listOf(MetaHit("Fire", "Heat Wave"), MetaHit("Flying")))
        assertEquals("Rillaboom, usage rank 1, Charizard is super effective with Heat Wave (Fire) and Flying", metaTargetSpoken(target, "Charizard"))
        val attacker = MetaAttacker("primarina", "Primarina", "primarina", "Water", 5, listOf(MetaHit("Water")))
        assertEquals("Primarina, usage rank 5, super effective on Charizard with Water", metaAttackerSpoken(attacker, "Charizard"))
        // Neither view's words are the old "It hits" / "Hits it".
        val src = java.io.File("src/main/java/app/pokihelp/feature/dex/DetailTabs.kt").readText()
        assertTrue("It hits" !in src && "Hits it" !in src)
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

    /** A row names one hit: the hardest, a known move before a bare type; the first of equals. */
    @Test fun theRowNamesTheBestHit() {
        val slide = MetaHit("Rock", "Rock Slide"); val quake = MetaHit("Ground", "Earthquake")
        assertEquals(BestHit(slide, 4.0), bestHit(listOf(quake to 2.0, slide to 4.0)))
        assertEquals(BestHit(quake, 2.0), bestHit(listOf(MetaHit("Dragon") to 2.0, quake to 2.0, slide to 2.0)))
        assertNull(bestHit(emptyList()))
    }

    /** Attackers count their usual moves too, not only their own types. */
    @Test fun attackersBringTheirSetMoves() {
        val m = meta(mon("incineroar", 1, 0.5, moves = listOf(Share("icepunch", 0.6))), mon("kingambit", 2, 0.4), mon("garchomp", 3, 0.3))
        val a = metaAttackers(m, sp("garchomp"), data)!!.list
        assertEquals(listOf("incineroar"), a.map { it.id })
        assertEquals(BestHit(MetaHit("Ice", "Ice Punch"), 4.0), a.single().best)
    }

    @Test fun noTargetsAndNoList() {
        // Dragonite's Dragon and Flying hit none of these for ×2 or more.
        val t = targets(meta(mon("kingambit", 1, 0.3), mon("corviknight", 2, 0.3), mon("dragonite", 3, 0.2)), "dragonite")
        assertTrue(t.list.isEmpty())
        assertEquals("Not super effective against any top meta Pokémon", NO_META_TARGETS)
        assertNull(metaTargets(DetailMeta(), sp("garchomp"), data, null))
    }
}
