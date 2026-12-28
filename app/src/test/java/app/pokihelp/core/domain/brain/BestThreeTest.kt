package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.domain.brain.BrainFixtures.data
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Best 6 as Strongest, Safest and Different: what each one promises, and fewer cards where there is no such team. */
class BestThreeTest {
    /** A search budget the clock never ends, so a busy machine reads the same teams. */
    private val CALM = 60_000L

    private fun brains() = listOf("bundled" to MetaBrainFixture.newBrain()) + if (LiveBrainFixture.present) listOf("live" to LiveBrainFixture.newBrain()) else emptyList()

    private fun check(label: String, b: DefaultTeamBrain, best: BestTeam, maxFakeOut: Int = 1): List<BestTeam> {
        val all = listOf(best) + best.alternatives
        println("== $label out=${best.timedOut}")
        all.forEach { t ->
            println("== ${t.kind.label} ${"%.1f".format(t.score.total)} ${t.score.grade}, usage place ${"%.0f".format(meanUsagePlace(b, t.slots))}, worst ${t.worst?.let { "${it.foe.name} ${"%.3f".format(it.trouble)} ${it.beatenBy.size} of 6" }}")
            t.slots.forEach { s -> println("==    ${s.speciesId} @${s.item} ${s.ability} ${s.nature} ${s.sp.hp}/${s.sp.atk}/${s.sp.def}/${s.sp.spa}/${s.sp.spd}/${s.sp.spe}: ${s.moves.joinToString(", ")}") }
        }
        assertEquals("$label: Strongest first, then in order", all.map { it.kind }.sorted(), all.map { it.kind })
        assertEquals("$label: one of each", all.size, all.map { it.kind }.toSet().size)
        assertEquals(BestKind.STRONGEST, best.kind)
        for (t in all) {
            val ms = b.membersOf(t.slots)
            assertEquals("$label ${t.kind}: no empty place", 6, ms.size)
            assertEquals("$label ${t.kind}: every place explained", 6, t.members.size)
            assertEquals("$label ${t.kind}: the shown score is the full one", b.score(t.slots).total, t.score.total, 1e-9)
            assertEquals("$label ${t.kind}: its own worst matchup", worstOf(b, t.slots)?.foe?.name, t.worst?.foe?.name)
            assertTrue("$label ${t.kind}: one Fake Out", ms.count { Role.FAKE_OUT in it.roles } <= maxFakeOut)
            for (s in t.slots) assertEquals("$label ${t.kind} ${s.speciesId}", emptyList<String>(), setProblems(data, s, speedPlan(ms)))
            assertTrue("$label: none scores above Strongest", t.score.total <= best.score.total + 1e-9)
        }
        for (i in all.indices) for (j in i + 1 until all.size) assertTrue("$label: ${all[i].kind} and ${all[j].kind}", sharedMembers(all[i], all[j]) <= BEST_KINDS_SHARED)
        all.firstOrNull { it.kind == BestKind.SAFEST }?.let {
            assertTrue(it.score.total >= best.score.total - SAFEST_WITHIN)
            assertTrue((it.worst?.trouble ?: 0.0) < best.worst!!.trouble)
        }
        all.firstOrNull { it.kind == BestKind.DIFFERENT }?.let {
            assertTrue(it.score.total >= best.score.total - DIFFERENT_WITHIN)
            assertTrue(meanUsagePlace(b, it.slots) > meanUsagePlace(b, best.slots))
        }
        return all
    }

    @Test fun bestSixGivesThreeTeamsThatFeelDifferent() = brains().forEach { (name, b) ->
        val all = check("$name Best 6", b, b.bestSix(BestSixOptions(ownedOnly = false, budgetMs = CALM)))
        // The bundled ladder's best team stands more than six points above every other core, so it has no second card.
        if (name == "live") assertTrue("only ${all.size}", all.size >= 2)
    }

    /** "Only my Pokémon" with nothing marked builds from all Pokémon, second cores too. */
    @Test fun nothingMarkedGivesTheSameThree() {
        val o = BestSixOptions(ownedOnly = false, anchor = "dragapult", budgetMs = CALM)
        fun shown(t: BestTeam) = (listOf(t) + t.alternatives).map { it.kind to it.slots }
        assertEquals(shown(MetaBrainFixture.newBrain().bestSix(o)), shown(MetaBrainFixture.newBrain().bestSix(o.copy(ownedOnly = true))))
    }

    @Test fun buildAroundKeepsTheAnchorInEach() = brains().forEach { (name, b) ->
        for (a in listOf("kingambit", "dragapult", "cameruptmega", "pelipper", "regigigas")) {
            val all = check("$name $a", b, b.bestSix(BestSixOptions(ownedOnly = false, anchor = a, budgetMs = CALM)))
            val id = anchorTarget(data, a)!!.speciesId
            for (t in all) assertEquals("$name $a ${t.kind}", id, t.slots[0].speciesId)
        }
    }

    @Test fun withNoTimeTheRulesStillHold() {
        val b = MetaBrainFixture.newBrain()
        for (a in listOf(null, "kingambit")) check("no time $a", b, b.bestSix(BestSixOptions(ownedOnly = false, anchor = a, budgetMs = 0)))
    }

    private fun owned(vararg ids: String) = MetaBrainFixture.usualTeam(*ids).map { OwnedEntry(it.speciesId!!, listOf(OwnedBuild("b-${it.speciesId}", "Mine", it))) }

    @Test fun aSmallCollectionGivesOneCard() {
        for (ids in listOf(arrayOf("farigiraf", "torkoal", "kingambit"), arrayOf("farigiraf", "torkoal", "camerupt", "kingambit", "sylveon", "gengar"))) {
            val b = MetaBrainFixture.newBrain(owned(*ids))
            val t = b.bestSix(BestSixOptions(ownedOnly = true))
            assertEquals(emptyList<BestTeam>(), t.alternatives)
            assertEquals(BestKind.STRONGEST, t.kind)
            assertEquals(6, t.slots.count { it.speciesId != null })
        }
    }

    /** The pool search alone answers for a collection: it runs once more without its first team's most used picks. */
    @Test fun aLargeCollectionGetsMoreThanOneCard() {
        val ids = MetaBrainFixture.brain.threatSource.usageTop.map { teamSpecies(it) }.distinct().filter { it in MetaBrainFixture.usualSets }.take(24)
        val b = MetaBrainFixture.newBrain(owned(*ids.toTypedArray()))
        val all = check("collection", b, b.bestSix(BestSixOptions(ownedOnly = true)))
        for (t in all) assertTrue(t.slots.all { it.speciesId in ids })
        println("== collection cards ${all.size}")
    }

    private fun teamSpecies(id: String) = anchorTarget(data, id)!!.speciesId

    /** The user's own choices leave one legal team: one card, no copy of it. */
    @Test fun strictOptionsGiveOneCard() {
        val b = MetaBrainFixture.newBrain()
        val first = b.bestSix(BestSixOptions(ownedOnly = false))
        val must = first.slots.mapNotNull { it.speciesId }.take(5).toSet()
        val t = b.bestSix(BestSixOptions(ownedOnly = false, mustInclude = must))
        assertEquals(emptyList<BestTeam>(), t.alternatives)
        assertTrue(t.slots.mapNotNull { it.speciesId }.containsAll(must))
    }

    /** Read on made-up finalists with set scores, so which kind takes which team is plain. */
    @Test fun theKindsArePickedByTheirOwnMeasure() {
        val b = MetaBrainFixture.newBrain()
        val used = MetaBrainFixture.brain.threatSource.usageTop.map(::teamSpecies).distinct().filter { it in MetaBrainFixture.usualSets }
        fun made(ids: List<String>, total: Double): BestTeam {
            val slots = MetaBrainFixture.usualTeam(*ids.toTypedArray())
            return BestTeam(slots, b.score(slots).copy(total = total), emptyList(), 0, false, 0)
        }
        val best = made(used.take(6), 85.0)
        val rare = made(used.drop(20).take(6), 80.0)
        fun kinds(vararg others: BestTeam) = bestThree(b, best, others.toList()).drop(1)
        assertEquals("the same team twice", emptyList<BestTeam>(), kinds(best, best.copy()))
        assertEquals("one core with a swapped slot", emptyList<BestTeam>(), kinds(made(used.take(5) + used[20], 85.0)))
        assertEquals("more than six points under", emptyList<BestTeam>(), kinds(made(used.drop(20).take(6), 78.9)))
        // Five points under is too far for Safest, near enough for Different.
        assertEquals(listOf(BestKind.DIFFERENT to rare.slots), kinds(rare).map { it.kind to it.slots })
        // Within four points the smaller worst matchup takes Safest, whichever of the two has it.
        val near = made(used.drop(6).take(6), 82.0)
        val safer = (worstOf(b, near.slots)?.trouble ?: 0.0) < worstOf(b, best.slots)!!.trouble
        assertEquals(safer, kinds(near).any { it.kind == BestKind.SAFEST })
    }
}
