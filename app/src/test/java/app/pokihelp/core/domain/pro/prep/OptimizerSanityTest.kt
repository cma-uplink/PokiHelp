package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.CHAMPIONS_NATURES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.camerupt
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.data
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.megaCamerupt
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.top
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.vsZard
import app.pokihelp.feature.calc.maxDamage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.management.ManagementFactory

/**
 * The optimizers as a VGC player reads them (owner 2026-12-27): legal Stat Points, Champions natures, legal items and never another
 * species' Mega Stone, no Choice item on a Protect set, never worse than the spread it has, the roles ordered as their names say, no
 * Speed under Trick Room unless it changes an order, the same answer twice, and within the time a phone allows.
 */
class OptimizerSanityTest {
    private val rules = data.rules
    private val stones = data.species.mapNotNull { it.megaItem }.toSet()

    private fun legal(what: String, sp: Stats, nature: Nature, item: String?, speciesId: String) {
        assertTrue("$what: SP per stat $sp", Stat.entries.all { sp[it] in 0..rules.maxSpPerStat })
        assertTrue("$what: SP total $sp", sp.total <= rules.maxSpTotal)
        assertTrue("$what: Champions nature $nature", nature in CHAMPIONS_NATURES)
        if (item != null) {
            assertTrue("$what: item $item exists", item in data.itemsById && item !in data.notInChampionsItems)
            if (item in stones) assertEquals("$what: only its own stone", data.speciesById.getValue(speciesId).megaItem, item)
        }
    }

    private fun cpu(block: () -> Unit): Long {
        val bean = ManagementFactory.getThreadMXBean()
        val t0 = bean.currentThreadCpuTime
        block()
        return (bean.currentThreadCpuTime - t0) / 1_000_000
    }

    // --- Max damage --------------------------------------------------------------------------------------------------------------

    @Test fun maxDamageOnAProtectSetPicksLifeOrbNotSpecs() {
        val r = maxDamage(data, vsZard(camerupt))
        val best = r.best!!
        legal("Camerupt", best.sp, best.nature, best.item, best.speciesId)
        assertEquals("lifeorb", best.item)
        assertTrue("never worse than now", best.maxPercent >= r.now.maxPercent)
        assertTrue("says why no Choice", r.notes.any { it.startsWith("Choice items left out") })
    }

    @Test fun maxDamageWithoutProtectTakesSpecsOverLifeOrb() {
        val noProtect = camerupt.copy(setMoves = listOf("eruption", "heatwave", "earthpower", "ancientpower"))
        val best = maxDamage(data, vsZard(noProtect)).best!!
        assertEquals("choicespecs", best.item)
        assertEquals(Nature.QUIET, best.nature) // Quiet stays: a Trick Room Camerupt keeps its −Speed
    }

    @Test fun maxDamageKeepsTheMegaStoneAndNeverGetsWorse() {
        for (move in listOf("heatwave", "earthpower", "ancientpower")) {
            val r = maxDamage(data, vsZard(megaCamerupt.copy(moveId = move)))
            assertEquals("cameruptite", r.lockedStone)
            listOfNotNull(r.best, r.fewest).forEach { b ->
                assertEquals("$move: item stays", "cameruptite", b.item)
                legal("Mega Camerupt $move", b.sp, b.nature, b.item, b.speciesId)
            }
            r.best?.let { assertTrue("$move: never worse", it.maxPercent >= r.now.maxPercent) }
        }
    }

    @Test fun maxDamageOffersABaseFormOnlyItsOwnStone() {
        val r = maxDamage(data, vsZard(camerupt.copy(moveId = "rockslide", setMoves = listOf("rockslide", "eruption", "earthpower", "protect"))))
        r.mega?.let { m ->
            assertEquals("cameruptmega", m.speciesId)
            assertEquals("cameruptite", m.item)
        }
        listOfNotNull(r.best, r.fewest).forEach { assertFalse("no stone on the base form's own builds", it.item in stones) }
    }

    @Test fun maxDamageIsFast() {
        val ms = cpu { maxDamage(data, vsZard(camerupt)); maxDamage(data, vsZard(megaCamerupt.copy(moveId = "ancientpower"))) }
        assertTrue("two Max damage runs took $ms ms of CPU", ms < 1_500)
    }

    // --- Vs meta -----------------------------------------------------------------------------------------------------------------

    private val cases: List<Triple<String, MetaSetup, Int>> by lazy {
        listOf(
            Triple("Camerupt", MetaSetup(camerupt, camerupt.setMoves, MetaSpeed.TRICK_ROOM), 20),
            Triple("Mega Camerupt", MetaSetup(megaCamerupt, megaCamerupt.setMoves, MetaSpeed.TRICK_ROOM), 20),
            Triple("Sneasler", MetaSetup(OptimizeFixtures.sneasler, OptimizeFixtures.sneasler.setMoves, MetaSpeed.PLAIN), 20),
            Triple("Camerupt top 50", MetaSetup(camerupt, camerupt.setMoves, MetaSpeed.TRICK_ROOM), 50),
            // Every rule also holds against the Top 50 (owner 2026-12-27: the shared Top N reaches 50).
            Triple("Mega Camerupt top 50", MetaSetup(megaCamerupt, megaCamerupt.setMoves, MetaSpeed.TRICK_ROOM), 50),
            Triple("Sneasler top 50", MetaSetup(OptimizeFixtures.sneasler, OptimizeFixtures.sneasler.setMoves, MetaSpeed.PLAIN), 50),
        )
    }
    private val results by lazy { cases.associate { (name, s, n) -> name to optimizeVsMeta(data, s, top(n))!! } }

    @Test fun vsMetaBuildsAreLegal() {
        for ((name, r) in results) for ((role, p) in r.plans) {
            legal("$name $role", p.sp, p.nature, p.item, p.speciesId)
            val side = cases.first { it.first == name }.second.me
            if ("protect" in side.setMoves) assertFalse("$name $role: no Choice on a Protect set", p.item?.startsWith("choice") == true)
        }
    }

    @Test fun vsMetaRolesAreOrderedAsTheirNamesSay() {
        for ((name, r) in results) {
            val o = r.plans.getValue(SpreadRole.OFFENSE)
            val b = r.plans.getValue(SpreadRole.BALANCED)
            val d = r.plans.getValue(SpreadRole.DEFENSIVE)
            val st = r.plans.getValue(SpreadRole.STALL)
            // Attack: full points in its attacking stat, so the most KOs; Bulk: the most foes that can't OHKO it.
            assertTrue("$name: Attack beats ≥ Balanced (${o.beaten} vs ${b.beaten})", o.beaten >= b.beaten)
            assertTrue("$name: Balanced beats ≥ Bulk (${b.beaten} vs ${d.beaten})", b.beaten >= d.beaten)
            assertTrue("$name: Balanced survives ≥ Attack (${b.notOhkod} vs ${o.notOhkod})", b.notOhkod >= o.notOhkod)
            assertTrue("$name: Bulk survives ≥ Balanced (${d.notOhkod} vs ${b.notOhkod})", d.notOhkod >= b.notOhkod)
            assertTrue("$name: Stall survives 2 hits ≥ Balanced (${st.notTwoHkod} vs ${b.notTwoHkod})", st.notTwoHkod >= b.notTwoHkod)
            val primary = if (name.startsWith("Sneasler")) Stat.ATK else Stat.SPA
            assertEquals("$name: Attack has full points in $primary", 32, o.sp[primary])
        }
    }

    @Test fun vsMetaIsNeverWorseThanNow() {
        for ((name, r) in results) {
            val now = r.now
            val o = r.plans.getValue(SpreadRole.OFFENSE)
            val d = r.plans.getValue(SpreadRole.DEFENSIVE)
            assertTrue("$name: Attack beats ${o.beaten} ≥ now ${now.beaten}", o.beaten >= now.beaten)
            assertTrue("$name: Bulk not OHKO'd ${d.notOhkod} ≥ now ${now.notOhkod}", d.notOhkod >= now.notOhkod)
        }
    }

    @Test fun trickRoomCameruptPutsNoPointInSpeed() {
        for (name in listOf("Camerupt", "Mega Camerupt", "Camerupt top 50", "Mega Camerupt top 50")) for ((role, p) in results.getValue(name).plans) {
            assertEquals("$name $role: 0 Speed under Trick Room", 0, p.sp.spe)
            assertTrue("$name $role: never +Speed under Trick Room", p.nature.plus != Stat.SPE)
        }
    }

    @Test fun outsideTrickRoomNoRoleGivesUpAFoeItMovesBefore() {
        // Owner 0.44.0: Sneasler Bulk went to 0 Speed. A fast Pokémon keeps every foe it outspeeds now, in every role.
        for (name in listOf("Sneasler", "Sneasler top 50")) {
        val r = results.getValue(name)
        val nowFirst = r.now.rows.filter { it.first }.map { it.speciesId }.toSet()
        assertTrue("Sneasler moves before someone now", nowFirst.isNotEmpty())
        for ((role, p) in r.plans) {
            val first = p.rows.filter { it.first }.map { it.speciesId }.toSet()
            assertTrue("Sneasler $role keeps its outspeeds: lost ${nowFirst - first} (Speed ${p.sp.spe})", first.containsAll(nowFirst))
            assertTrue("Sneasler $role keeps Speed points", p.sp.spe > 0)
        }
        }
    }

    @Test fun supportPutsNothingInAttack() {
        for ((name, r) in results) r.plans[SpreadRole.SUPPORT]?.let { p ->
            assertEquals("$name: no Atk", 0, p.sp.atk)
            assertEquals("$name: no SpA", 0, p.sp.spa)
            assertTrue("$name: no +attack nature", p.nature.plus != Stat.ATK && p.nature.plus != Stat.SPA)
        }
    }

    @Test fun anItemPickedForItsEffectStays() {
        // Sneasler's White Herb (Unburden) does nothing the counts see: it stays and the plan says so.
        for (name in listOf("Sneasler", "Sneasler top 50")) {
            val r = results.getValue(name)
            r.plans.values.forEach { assertEquals("whiteherb", it.item) }
            assertTrue(r.notes.any { it.startsWith("Item stays White Herb") })
        }
    }

    @Test fun vsMetaIsDeterministic() {
        val (_, s, n) = cases.first()
        val a = optimizeVsMeta(data, s, top(n))!!
        val b = optimizeVsMeta(data, s, top(n))!!
        assertEquals(a.plans.mapValues { Triple(it.value.nature, it.value.sp, it.value.item) }, b.plans.mapValues { Triple(it.value.nature, it.value.sp, it.value.item) })
    }

    @Test fun topNChangesTheFoesAndTheCounts() {
        val s = cases.first().second
        val ten = optimizeVsMeta(data, s, top(10))!!
        val thirty = optimizeVsMeta(data, s, top(30))!!
        assertEquals(10, ten.foes)
        assertEquals(30, thirty.foes)
        assertTrue(metaSummary(thirty.now, 30).startsWith("Beats ") && "of the top 30" in metaSummary(thirty.now, 30))
        assertTrue("more foes, more counted", thirty.now.beaten + thirty.now.notOhkod > ten.now.beaten + ten.now.notOhkod)
        assertEquals(30, thirty.plans.getValue(SpreadRole.OFFENSE).rows.size)
    }

    @Test fun vsMetaIsFastAtTopFifty() {
        val setup = MetaSetup(camerupt, camerupt.setMoves, MetaSpeed.TRICK_ROOM)
        optimizeVsMeta(data, setup, top(20)) // warm the JIT, as a phone's ART has the code compiled
        val ms = cpu { optimizeVsMeta(data, setup, top(50)) }
        // A desktop CPU is about 3× a mid phone: 2 s here stays under the 6 s phone budget.
        assertTrue("top 50 took $ms ms of CPU", ms < 2_000)
    }

}
