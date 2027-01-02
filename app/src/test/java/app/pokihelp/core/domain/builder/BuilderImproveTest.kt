package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.TeamMatchups
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest.Companion.ownerTeam
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.WHOLE_FIT_MIN
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.fitTeam
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.wholeFit
import app.pokihelp.core.domain.displayName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

/** One builder, Task 1: better, meta, fix and tune, with their limits. */
class BuilderImproveTest {
    private val brain = MetaBrainFixture.brain
    private val none = { _: BuilderRequest, _: Int?, _: () -> Unit -> BuilderChoice("", null, emptyList()) }

    private fun run(r: BuilderRequest, on: DefaultTeamBrain = brain): BuilderResult = builderImprove(on, r, topSets = { n -> MetaBrainFixture.brainAt(n).allThreats }, choose = none).also { log(r, it) }

    private fun log(r: BuilderRequest, o: BuilderResult) {
        println("== ${r.task} ${r.limit} ${r.style} ${r.problem ?: ""} ${r.foes}: ${"%.1f".format(o.before.total)} ${o.before.grade} -> ${"%.1f".format(o.after.total)} ${o.after.grade} timedOut=${o.timedOut} beaten=${o.beaten}")
        o.changes.forEach { println("  change ${it.kind} ${it.who}: ${it.from} -> ${it.to} (${"%+.2f".format(it.gain)}) ${it.reason.lines()} ${it.source ?: ""}") }
        o.more.forEach { println("  more ${it.kind} ${it.who}: ${it.from} -> ${it.to} (${"%+.2f".format(it.gain)}) ${it.reason.lines()}") }
        println("  gains ${o.gains} costs ${o.costs} lock ${o.lockCost} verdict ${o.verdict}")
    }

    private fun sound(r: BuilderRequest, o: BuilderResult, on: DefaultTeamBrain = brain) {
        val end = applyChanges(r.slots, o.changes)
        assertEquals("before", on.score(r.slots).total, o.before.total, 1e-6)
        assertEquals("the score of exactly the changes", on.score(end).total, o.after.total, 1e-6)
        for (c in o.changes) {
            val without = applyChanges(r.slots, o.changes.filterNot { it === c })
            assertEquals("${c.who} ${c.to}: its real share", o.after.total - on.score(without).total, c.gain, 1e-6)
            assertTrue("a reason: $c", c.reason.isNotBlank())
        }
        val swaps = o.changes.count { it.kind == ChangeKind.SWAP }
        assertTrue("$swaps swaps", swaps <= r.limit.members)
        assertTrue("an honest word when nothing changes", o.changes.isNotEmpty() || !o.verdict.isNullOrBlank())
        for (m in o.more) assertTrue("the limit holds for ${m.to} too", applyChanges(end, listOf(m)).indices.count { i -> r.slots[i].speciesId != null && applyChanges(end, listOf(m))[i].speciesId != r.slots[i].speciesId } <= r.limit.members)
        // A row for a Pokémon that is not on the team would change somebody else's set.
        for (m in o.more.filter { it.kind != ChangeKind.SWAP && it.kind != ChangeKind.ADD && !it.who.startsWith("Slot") })
            assertTrue("${m.who} is there for ${m.from} -> ${m.to}", displayName(data.speciesById.getValue(end[m.slot].speciesId!!)).substringBefore('-') in m.who)
        for (line in o.gains + o.costs + listOfNotNull(o.verdict, o.lockCost)) assertFalse("no win chance: $line", "%" in line && "hit" !in line)
    }

    @Test fun setsOnlyNeverSwaps() {
        val r = BuilderRequest(BuilderTask.BETTER, ownerTeam, limit = ChangeLimit.SETS)
        val o = run(r)
        sound(r, o)
        assertEquals(ownerTeam.map { it.speciesId }, applyChanges(ownerTeam, o.changes).map { it.speciesId })
        assertTrue(o.more.none { it.kind == ChangeKind.SWAP })
    }

    @Test fun fewSwapsAtMostTwoAndNeverTheProtected() {
        for (limit in listOf(ChangeLimit.FEW, ChangeLimit.ANY)) {
            val r = BuilderRequest(BuilderTask.BETTER, ownerTeam, main = "heatran", limit = limit)
            val o = run(r)
            sound(r, o)
            val end = applyChanges(ownerTeam, o.changes)
            assertEquals("the main Pokémon stays", "heatran", end[4].speciesId)
            assertEquals("the only setter stays", "farigiraf", end[3].speciesId)
            assertTrue("trickroom" in end[3].moves)
            assertTrue(o.after.total >= o.before.total)
        }
    }

    @Test fun everythingLockedSaysSo() {
        val locked = ownerTeam.map { it.copy(keep = setOf(0, 1, 2, 3), locks = SlotLocks(true, true, true, true, true)) }
        for (task in listOf(BuilderTask.BETTER, BuilderTask.META, BuilderTask.FIX, BuilderTask.TUNE)) {
            val r = BuilderRequest(task, locked, limit = ChangeLimit.ANY, problem = BuilderProblem.Type("Fairy").takeIf { task == BuilderTask.FIX })
            val o = run(r)
            assertTrue(o.changes.isEmpty() && o.more.isEmpty())
            assertTrue(o.verdict!!, "locked" in o.verdict!!)
            // One move left open: it runs, changes that move at most, and has words when nothing helps.
            val one = r.copy(slots = locked.mapIndexed { i, s -> if (i == 5) s.copy(keep = setOf(0, 1, 2)) else s })
            val p = run(one)
            sound(one, p)
            val end = applyChanges(one.slots, p.changes)
            assertEquals(one.slots.map { it.copy(moves = it.moves.take(3)) }, end.map { it.copy(moves = it.moves.take(3)) })
        }
    }

    @Test fun tuneIsOneAnswerPerMember() {
        val r = BuilderRequest(BuilderTask.TUNE, ownerTeam)
        val o = run(r)
        sound(r, o)
        assertEquals(o.changes.size, o.changes.map { it.slot }.distinct().size)
        assertTrue(o.changes.none { it.kind == ChangeKind.SWAP } && o.more.isEmpty())
        assertTrue("no row under a point: ${o.changes.map { it.gain }}", o.changes.all { it.gain >= 1.0 || app.pokihelp.core.domain.brain.setProblems(data, ownerTeam[it.slot]).isNotEmpty() })
        // The same judge as Fit whole team, which never ends below Optimize vs meta; each set left alone was worth less than a point.
        assertTrue(o.after.total >= wholeFit(brain, ownerTeam)!!.after - WHOLE_FIT_MIN - (ownerTeam.size - o.changes.size))
        val one = run(BuilderRequest(BuilderTask.TUNE, ownerTeam, onlySlot = 5))
        assertTrue(one.changes.all { it.slot == 5 })
        assertTrue(one.changes.isNotEmpty() || "Primarina" in one.verdict!!)
    }

    @Test fun tuneFindsTheBestSetWithTheLock() {
        val bare = ownerTeam.toMutableList().also { it[4] = TeamSlot("heatran", "flashfire", "airballoon", locks = SlotLocks(item = true)) }
        val r = BuilderRequest(BuilderTask.TUNE, bare, onlySlot = 4)
        val o = run(r)
        sound(r, o)
        val end = applyChanges(bare, o.changes)[4]
        assertEquals("airballoon", end.item)
        assertTrue("the rest is filled in", end.moves.all { it != null } && end.sp.total > 0)
    }

    @Test fun pickedFoesCountMoreAndTheGradeStaysTheNormalOne() {
        val foes = linkedSetOf("sneasler", "kingambit", "garchomp", "incineroar")
        val r = BuilderRequest(BuilderTask.META, ownerTeam, foes = foes)
        val o = run(r)
        sound(r, o)
        o.beaten?.let { (won, of) -> assertTrue("$won of $of", won in 0..of && of >= 20) }
        assertEquals("a count only for changes", o.changes.isEmpty(), o.beaten == null)
        assertTrue("at most a point for them", o.after.total >= o.before.total - 1.0)
    }

    /** Owner 2027-01-01: beat as many of the chosen top as it can, "dont just give them all attack moves". */
    @Test fun theMetaIsBeatenFurtherAndNoSetIsOnlyAttacks() {
        fun beaten(slots: List<TeamSlot>, n: Int) = TeamMatchups(MetaBrainFixture.brainAt(n), slots).all.count { it.beatenBy.isNotEmpty() }
        fun attacksOnly(s: TeamSlot) = s.moves.size == 4 && s.moves.all { it != null && it != "fakeout" && brain.data.movesById[it]?.category != "Status" }
        val weak = MetaBrainFixture.usualTeam("torkoal", "venusaur", "vivillon", "sylveon", "espeon", "slowbro")
        for ((slots, n, also) in listOf(Triple(ownerTeam, 10, emptySet()), Triple(ownerTeam, 50, emptySet()), Triple(weak, 20, setOf("noivern")), Triple(weak, 50, setOf("noivern", "golisopod")), Triple(MetaBrainFixture.usualTeam("garchomp", "dragonite", "gholdengo", "rillaboom", "politoed", "basculegionf"), 50, setOf("golisopod")))) {
            val r = BuilderRequest(BuilderTask.META, slots, top = n, foes = also)
            val o = run(r)
            sound(r, o)
            val end = applyChanges(slots, o.changes)
            println("top $n: ${beaten(slots, n)} -> ${beaten(end, n)}")
            assertTrue("never fewer of the chosen ones", beaten(end, n) >= beaten(slots, n))
            if (slots === weak) assertTrue("more of them", beaten(end, n) > beaten(slots, n))
            if (n == 50) assertTrue("the whole top 50 counts: ${o.gains} ${o.verdict}", listOfNotNull(o.beaten?.let { "of the ${it.second}" }, o.verdict).any { "of the ${MetaBrainFixture.brainAt(n).allThreats.let { top -> top.size + also.count { id -> top.none { it.speciesId == id } } }}" in it || "of the top $n" in it })
            assertTrue("at most a point of the grade", o.after.total >= o.before.total - 1.0)
            end.forEachIndexed { i, s ->
                if (s.moves != slots[i].moves && s.item != "assaultvest" && s.item?.startsWith("choice") != true && !attacksOnly(slots[i]))
                    assertFalse("${s.speciesId} ${s.moves}", attacksOnly(s) && brain.allThreats.none { it.speciesId == s.speciesId && attacksOnly(it) })
            }
        }
    }

    @Test fun fixGivesTheChoiceAndSetFixes() {
        var asked: BuilderRequest? = null
        for (p in listOf(BuilderProblem.Foe("sneasler"), BuilderProblem.Type("Fairy"), BuilderProblem.Style(BuilderStyle.TAILWIND), BuilderProblem.LostMatch(listOf("sneasler", "kingambit", "garchomp").map { BuilderProblem.Foe(it) }))) {
            val r = BuilderRequest(BuilderTask.FIX, ownerTeam, problem = p)
            val o = builderImprove(brain, r) { q, place, _ -> asked = q; assertNull(place); wildChoice(q).copy(best = null, alsoGood = emptyList(), alreadyFine = "Fine already.") }
            log(r, o)
            sound(r, o)
            assertEquals(p, asked!!.problem)
            assertNotNull(o.choice)
            assertTrue("sets only", (o.changes + o.more).none { it.kind == ChangeKind.SWAP })
        }
    }

    @Test fun aStyleIsReachedWithinTheLimit() {
        for (style in listOf(BuilderStyle.TAILWIND, BuilderStyle.BOTH, BuilderStyle.WEATHER, BuilderStyle.HYPER_OFFENSE, BuilderStyle.BALANCE)) {
            val asked = BuilderRequest(BuilderTask.BETTER, ownerTeam, style = style)
            val need = builderCheck(brain, asked).style
            if (need != null) {
                val stopped = run(asked)
                assertTrue("not before the player allowed it", stopped.changes.isEmpty())
                assertEquals(need.text, stopped.verdict)
            }
            val r = need?.allowed ?: asked
            val o = run(r)
            sound(r, o)
            assertTrue("$style: ${o.verdict}", o.changes.isNotEmpty())
            val end = applyChanges(ownerTeam, o.changes)
            for (m in o.more) assertTrue("$style stays with ${m.from} -> ${m.to}", hasStyle(data, applyChanges(end, listOf(m)), style) { memberFacts(data, it) })
            if (style == BuilderStyle.WEATHER) {
                val said = o.changes.map { it.reason }
                assertTrue("the weather is named, not Tailwind: $said", said.any { "Sets " in it && " for the team" in it || "Gains from the team's" in it } && said.none { "Sets Tailwind" in it })
            }
            assertTrue("$style", hasStyle(data, applyChanges(ownerTeam, o.changes), style) { memberFacts(data, it) })
        }
    }

    @Test fun ownedOnlyAndLeftOutHold() {
        val owned = MetaBrainFixture.newBrain((ownerTeam.map { it.speciesId!! } + listOf("incineroar", "sinistcha", "torkoal", "kingambit")).map { OwnedEntry(it) })
        val r = BuilderRequest(BuilderTask.BETTER, ownerTeam, limit = ChangeLimit.ANY, ownedOnly = true, exclude = setOf("kingambit"))
        val o = run(r, owned)
        sound(r, o, owned)
        val came = (applyChanges(ownerTeam, o.changes) + o.more.map { it.apply(applyChanges(ownerTeam, o.changes)[it.slot]) }).mapNotNull { it.speciesId } - ownerTeam.mapNotNull { it.speciesId }.toSet()
        assertTrue("$came", came.all { it in setOf("incineroar", "sinistcha", "torkoal") })
    }

    @Test fun aSmallTeamIsFilled() {
        val r = BuilderRequest(BuilderTask.BETTER, ownerTeam.take(4), limit = ChangeLimit.SETS)
        val o = run(r)
        val six = r.copy(slots = sixPlaces(r.slots))
        sound(six, o)
        val end = applyChanges(six.slots, o.changes)
        assertEquals(ownerTeam.take(4).map { it.speciesId }, end.take(4).map { it.speciesId })
        assertTrue("empty places are filled", end.count { it.speciesId != null } > 4)
        assertNotNull(run(BuilderRequest(BuilderTask.TUNE, listOf(ownerTeam[4]))).verdict ?: "")
    }

    @Test fun aLockThatCostsIsSaidOnce() {
        // Heatran with a locked Splash-like waste of an item and points: the set would score higher without them.
        val slots = ownerTeam.toMutableList().also { it[4] = it[4].copy(sp = app.pokihelp.core.data.Stats.ZERO, nature = app.pokihelp.core.domain.Nature.TIMID, locks = SlotLocks(points = true, nature = true)) }
        val o = run(BuilderRequest(BuilderTask.TUNE, slots))
        val free = fitTeam(brain, slots, 4)!!
        println("free ${free.before} -> ${free.after}")
        if (free.after - free.before >= 2.0) assertTrue("${o.lockCost}", o.lockCost!!.let { "Heatran" in it && "Stat Points" in it && it.lines().size == 1 })
        assertEquals(slots[4].sp, applyChanges(slots, o.changes)[4].sp)
        assertEquals("a lock alone changes no score", brain.score(ownerTeam).total, brain.score(ownerTeam.map { it.copy(locks = SlotLocks(true, true, true, true, true)) }).total, 0.0)
    }

    @Test fun cancelEndsItAndProgressNeverGoesBack() {
        var calls = 0
        val shares = ArrayList<Float>()
        val stopped = runCatching { builderImprove(brain, BuilderRequest(BuilderTask.BETTER, ownerTeam), { if (++calls > 20) throw CancellationException("stop") }, { shares += it.share }, choose = none) }
        assertTrue(stopped.exceptionOrNull() is CancellationException)
        shares.clear()
        builderImprove(brain, BuilderRequest(BuilderTask.TUNE, ownerTeam), onProgress = { shares += it.share }, choose = none)
        assertEquals(shares.sorted(), shares)
        assertEquals(1f, shares.last(), 0f)
    }
}
