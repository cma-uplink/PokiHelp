package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.defaultBuild
import app.pokihelp.feature.teams.moveHit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Owner request after 0.39.1: a Matchups meta row's detail sheet. Every number must be the calc engine's own. */
class MatchupDetailTest {
    private val data = RealData.data
    private val noSets = MatchupSets(doubles = true, sources = emptyList())

    @Test fun koTextIsTheCalcsWording() {
        assertEquals("OHKO", koText(KoResult(1, 1.0), immune = false))
        assertEquals("2HKO", koText(KoResult(2, 1.0), immune = false))
        assertEquals("3HKO", koText(KoResult(3, 1.0), immune = false))
        assertEquals("56.3% chance to OHKO", koText(KoResult(1, 0.5625), immune = false))
        assertEquals("Survives 5+ hits", koText(null, immune = false))
        assertEquals("No effect", koText(null, immune = true))
        assertEquals("likely OHKOs", koVerb(1, sure = false))
        assertEquals("2HKOs", koVerb(2, sure = true))
    }

    @Test fun koWordsAreShort() {
        assertEquals("56% OHKO", koLabel("56% chance to OHKO")); assertEquals("3 hits", koLabel("3HKO")); assertEquals("2HKO", koLabel("2HKO")); assertEquals("OHKO", koLabel("OHKO"))
    }

    @Test fun verdictWording() {
        val pika = Duelist("Pikachu", "Thunderbolt", uses = 1, turns = 1, sure = true)
        val prim = Duelist("Primarina", "Moonblast", uses = 2, turns = 2, sure = true)
        assertEquals("Pikachu outspeeds and OHKOs with Thunderbolt" to 0, verdictText(pika, prim, Order.FIRST, byPriority = false))
        // Slower, but it needs fewer hits: it still gets there first.
        assertEquals("Pikachu OHKOs first with Thunderbolt" to 0, verdictText(pika, prim, Order.LAST, byPriority = false))
        assertEquals("Pikachu moves first and OHKOs with Thunderbolt" to 0, verdictText(pika, prim, Order.FIRST, byPriority = true))
        val slowPika = pika.copy(uses = 3, turns = 3, sure = false)
        assertEquals("Primarina 2HKOs first with Moonblast" to 1, verdictText(slowPika, prim, Order.FIRST, byPriority = false))
        assertEquals("Primarina outspeeds and 2HKOs with Moonblast" to 1, verdictText(slowPika, prim, Order.LAST, byPriority = false))
        // Equal hits: whoever moves first; a tie is said as one.
        val even = pika.copy(uses = 2, turns = 2, sure = false)
        assertEquals("Pikachu outspeeds and likely 2HKOs with Thunderbolt" to 0, verdictText(even, prim, Order.FIRST, byPriority = false))
        assertEquals("Speed tie: both 2HKO each other" to null, verdictText(even, prim, Order.TIE, byPriority = false))
        assertEquals("Neither KOs the other within 5 hits" to null, verdictText(pika.copy(uses = null, turns = null), prim.copy(uses = null, turns = null), Order.FIRST, false))
        assertEquals("Neither can damage the other with these sets" to null, verdictText(Duelist("A", null, null, null, false), Duelist("B", null, null, null, false), Order.TIE, false))
        // No "win %" wording, ever.
        listOf(verdictText(pika, prim, Order.FIRST, false), verdictText(slowPika, prim, Order.FIRST, false)).forEach { assertFalse(it.first.contains("win", ignoreCase = true)) }
    }

    @Test fun speedWording() {
        assertEquals("Pikachu moves first (154 vs 112)", speedText("Pikachu", 154, "Thunderbolt", 0, "Primarina", 112, "Moonblast", 0, false))
        assertEquals("Primarina moves first (154 vs 112)", speedText("Pikachu", 112, "Thunderbolt", 0, "Primarina", 154, "Moonblast", 0, false))
        assertEquals("Speed tie (112 vs 112)", speedText("Pikachu", 112, "Thunderbolt", 0, "Primarina", 112, "Moonblast", 0, false))
        assertEquals("Pikachu moves first: Quick Attack has priority +1", speedText("Pikachu", 90, "Quick Attack", 1, "Primarina", 112, "Moonblast", 0, true))
        assertEquals("Primarina moves first: Focus Punch has priority −3", speedText("Pikachu", 154, "Focus Punch", -3, "Primarina", 112, "Moonblast", 0, true))
    }

    @Test fun strongAgainstPutsThisPokemonOnTheAttack() {
        val d = matchupDetail(data, "garchomp", "kingambit", MetaView.STRONG_AGAINST, noSets, listOf(MetaHit("Ground", "Earthquake")))!!
        assertEquals("Garchomp", d.attacker.name)
        assertEquals("Kingambit", d.defender.name)
        assertEquals("Garchomp", d.page.name)
        assertEquals("earthquake", d.best.first().moveId)
        assertTrue(d.best.first().effectiveness >= 2.0)
        // The engine's numbers, exactly: the same call the Counters screen makes.
        val field = broughtField(data, d.attacker.side, d.defender.side, doubles = true)
        val direct = moveHit(data, d.attacker.side, "earthquake", d.defender.side, field)
        assertEquals(direct.damage.minPercent, d.best.first().minPercent, 0.0)
        assertEquals(direct.damage.maxPercent, d.best.first().maxPercent, 0.0)
        assertEquals(koText(direct.ko, false), d.best.first().ko)
        // Earthquake is a spread move: in Doubles its ×0.75 is said.
        assertTrue(d.best.first().notes.contains("spread ×0.75"))
        assertNotNull(d.reply)
        assertNotNull(d.calc)
        assertEquals("garchomp", d.calc!!.attacker.speciesId)
        assertFalse(d.calc!!.attacker.intimidate || d.calc!!.defender.intimidate)
    }

    @Test fun threatenedByPutsTheRowOnTheAttack() {
        val d = matchupDetail(data, "garchomp", "dragonite", MetaView.THREATENED_BY, noSets, listOf(MetaHit("Dragon")))!!
        assertEquals("Dragonite", d.attacker.name)
        assertEquals("Garchomp", d.defender.name)
        assertEquals("Garchomp", d.page.name)
        assertEquals("Dragon", d.best.first().type)
        assertEquals("dragonite", d.calc!!.attacker.speciesId)
        // The rows' hits per view: moves for Strong against, types for Threatened by.
        val attackers = MetaAttackers(listOf(MetaAttacker("dragonite", "Dragonite", "dragonite", "Dragon", 6, listOf(MetaHit("Dragon")))), "", "", "")
        assertEquals(listOf(MetaHit("Dragon")), metaRowHits(MetaView.THREATENED_BY, "dragonite", null, attackers))
        assertEquals(emptyList<MetaHit>(), metaRowHits(MetaView.STRONG_AGAINST, "dragonite", null, attackers))
    }

    @Test fun noSetDataUsesTypicalBuilds() {
        val d = matchupDetail(data, "garchomp", "kingambit", MetaView.STRONG_AGAINST, noSets, emptyList())!!
        assertEquals("Typical builds", d.source)
        val typical = defaultBuild(data, data.speciesById.getValue("garchomp"))
        assertEquals(typical.nature, d.page.side.nature)
        assertEquals(typical.sp, d.page.side.sp)
        assertNull(d.page.source)
        // With no qualifying hits the strongest move alone is listed, and not tagged.
        assertEquals(1, d.best.size)
        assertFalse(d.best.single().strongest)
        assertEquals("No boosts, no field", d.field)
    }

    @Test fun mostCommonSetsComeFromTheUsageData() {
        val chomp = mon(
            "garchomp", 1, 0.4, items = listOf(Share("choicescarf", 0.6)), abilities = listOf(Share("roughskin", 0.9)),
            moves = listOf(Share("earthquake", 0.9), Share("dragonclaw", 0.7), Share("rockslide", 0.6), Share("protect", 0.3)),
            spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 0.5)),
        )
        val f = format(chomp, mon("kingambit", 2, 0.3))
        val meta = DetailMeta(usage = usageFile(doubles = f), shown = ShownUsage(f, live = false, updated = null))
        val sets = matchupSets(meta)
        assertEquals(listOf("Smogon, Nov 2026"), sets.sources.map { it.label })
        val d = matchupDetail(data, "garchomp", "kingambit", MetaView.STRONG_AGAINST, sets, listOf(MetaHit("Ground", "Earthquake")))!!
        assertEquals(Nature.JOLLY, d.page.side.nature)
        assertEquals("Choice Scarf", d.page.item)
        assertEquals("Rough Skin", d.page.ability)
        assertEquals("2 HP / 32 Atk / 32 Spe", d.page.spread)
        // Kingambit has no sets in the file: its typical build, and the source line says which is which.
        assertEquals("Garchomp: most common set, Smogon, Nov 2026 · Kingambit: typical build", d.source)
        // Both from the file: one source for both.
        val both = MatchupSets(true, sets.sources)
        val twoSets = matchupDetail(data, "garchomp", "garchomp", MetaView.STRONG_AGAINST, both, emptyList())!!
        assertEquals("Most common sets · Smogon, Nov 2026", twoSets.source)
        // Live ranks shown: the live list comes first, credited by name and date.
        val live = matchupSets(meta.copy(shown = ShownUsage(f, live = true, updated = "2026-12-22")))
        assertEquals(listOf("Pokémon Champions Battle Data, 22 Dec 2026", "Smogon, Nov 2026"), live.sources.map { it.label })
    }

    @Test fun trickRoomLineOnlyWhenSpeedDecides() {
        val d = matchupDetail(data, "garchomp", "kingambit", MetaView.STRONG_AGAINST, noSets, listOf(MetaHit("Ground", "Earthquake")))!!
        if (d.speed.startsWith("Speed tie") || d.speed.contains("priority")) assertNull(d.trickRoom) else assertNotNull(d.trickRoom)
        assertTrue(d.speed.matches(Regex(".+ moves first \\(\\d+ vs \\d+\\)|Speed tie \\(\\d+ vs \\d+\\)|.+ moves first: .+ has priority .+")))
        assertEquals(Edge.PAGE, Edge.entries.first())
        assertEquals("Iron Hands'", possessive("Iron Hands"))
        assertEquals("Garchomp's", possessive("Garchomp"))
    }
}
