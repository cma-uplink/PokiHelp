package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import app.pokihelp.core.domain.pro.prep.RoleChoice
import app.pokihelp.core.domain.pro.prep.SpreadRole
import app.pokihelp.core.domain.pro.prep.applyPlan
import app.pokihelp.core.domain.pro.prep.metaSetupFor
import app.pokihelp.core.domain.pro.prep.optimizeTeam
import app.pokihelp.core.domain.pro.prep.optimizeVsMeta
import app.pokihelp.feature.teams.brainui.otherPicks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Property (owner 2026-12-27, "suggests sets that make no sense"): no engine proposes a set with [setProblems]. Each test runs one
 * engine over the anchors below or the owner's Trick Room team, lists every senseless set it finds, and expects none.
 */
class SetSenseEnginesTest {
    private val brain get() = MetaBrainFixture.brain
    private val anchors = listOf(
        "salamence", "garchomp", "cameruptmega", "incineroar", "farigiraf", "whimsicott", "kingambit", "charizardmegay",
        "archaludon", "gyarados", "pelipper", "sinistcha",
    )
    private val owner get() = OptimizeFixtures.ownerTeam
    private val found = LinkedHashSet<String>()
    private var seen = 0

    private fun look(engine: String, s: TeamSlot, bulkRole: Boolean = false) {
        if (s.speciesId == null) return
        seen++
        val locks = s.moves.filterNotNull().filter { misplacedMove(it, brain.builds.usageOf(s).moveShares[it] ?: 0.0, null, s.item) }
        if (locks.isNotEmpty()) found += "$engine: ${describe(s)}: locks itself in with $locks"
        val problems = setProblems(data, s, bulkRole = bulkRole)
        if (problems.isNotEmpty()) found += "$engine: ${describe(s)}: $problems"
    }

    /** [next] made from the user's own [was]: only what the engine brought counts, not a clash [was] had already (Specs with Protect). */
    private fun lookChange(engine: String, was: TeamSlot, next: TeamSlot) {
        if (was.speciesId != next.speciesId) return look(engine, next)
        seen++
        val locks = next.moves.filterNotNull().filter { it !in was.moves && misplacedMove(it, brain.builds.usageOf(next).moveShares[it] ?: 0.0, null, next.item) }
        if (locks.isNotEmpty()) found += "$engine: ${describe(next)}: locks itself in with $locks"
        val problems = setProblems(data, next) - setProblems(data, was).toSet()
        if (problems.isNotEmpty()) found += "$engine: ${describe(next)}: $problems"
    }

    private fun describe(s: TeamSlot) = "${s.speciesId} @ ${s.item}, ${s.nature}, ${s.sp.run { "$hp/$atk/$def/$spa/$spd/$spe" }}, ${s.moves.filterNotNull()}"

    private fun done() {
        println("SETSENSE checked $seen sets, ${found.size} senseless")
        found.forEach { println("SETSENSE $it") }
        assertTrue("some sets were proposed", seen > 0)
        assertEquals(found.joinToString("\n"), 0, found.size)
    }

    private fun legal(engine: String, team: List<TeamSlot>) {
        val items = team.mapNotNull { it.item }
        if (items.size != items.toSet().size) found += "$engine: Item Clause broken: $items"
        for (s in team) if (s.sp.total > data.rules.maxSpTotal) found += "$engine: ${s.speciesId} has ${s.sp.total} Stat Points"
    }

    /** Best 6 and Build around: the pool search's team, TeamSearch's teams and the shown one with its other cores. */
    @Test fun buildAround() {
        for (a in anchors) {
            val t = brain.bestSix(BestSixOptions(ownedOnly = false, anchor = a))
            for (team in listOf(t) + t.alternatives) { team.slots.forEach { look("Build around $a", it) }; team.members.forEach { look("Build around $a pick", it.candidate.slot) }; legal("Build around $a", team.slots) }
        }
        done()
    }

    @Test fun poolSearch() {
        for (a in listOf<String?>(null) + anchors) {
            val t = BestSix(brain).run(BestSixOptions(ownedOnly = false, anchor = a), {}, {})
            t.slots.forEach { look("Best 6 pool $a", it) }
            legal("Best 6 pool $a", t.slots)
        }
        done()
    }

    @Test fun bestSix() {
        val t = brain.bestSix(BestSixOptions(ownedOnly = false))
        for (team in listOf(t) + t.alternatives) { team.slots.forEach { look("Best 6", it) }; legal("Best 6", team.slots) }
        for (i in t.slots.indices) otherPicks(brain, t, i, emptySet(), false).forEach { look("Other picks $i", it.candidate.slot) }
        done()
    }

    @Test fun stepByStep() {
        val g = GuidedBuild(brain)
        for (a in anchors) {
            val slot = g.anchorSlot(a) ?: continue
            look("Step by step anchor", slot)
            val team = listOf(slot) + List(5) { TeamSlot() }
            for (lane in GuidedLane.entries) g.picks(team, lane).forEach { look("Step by step $a $lane", it.candidate.slot) }
            if (a in anchors.take(4)) g.autoRest(team)?.let { t -> t.forEach { look("Auto the rest $a", it) }; legal("Auto the rest $a", t) }
        }
        done()
    }

    @Test fun slotPicksAndItems() {
        for (a in anchors) {
            val slot = GuidedBuild(brain).anchorSlot(a) ?: continue
            val team = listOf(slot) + List(5) { TeamSlot() }
            val f = brain.fillGaps(team, limit = 12)
            (f.owned + f.notOwned).forEach { look("Slot picks $a", it.candidate.slot) }
            slotPicksViaSearch(brain, team, 1).forEach { look("Slot search $a", it.candidate.slot) }
            brain.itemsFor(team, 0, 12).suggested.forEach { if (!itemMakesSense(data, slot, it.itemId)) found += "Items $a: ${it.itemId} on ${describe(slot)}" }
        }
        for (i in owner.indices) {
            val open = owner.toMutableList().also { it[i] = TeamSlot() }
            val f = brain.fillGaps(open, limit = 12)
            (f.owned + f.notOwned).forEach { look("Slot picks owner $i", it.candidate.slot) }
            brain.itemsFor(owner, i, 12).suggested.forEach { if (!itemMakesSense(data, owner[i], it.itemId)) found += "Items owner: ${it.itemId} on ${describe(owner[i])}" }
        }
        done()
    }

    /** Every species' own proposed build and its live top set as a swap brings it. */
    @Test fun proposedBuilds() {
        for (s in brain.roster) {
            look("Proposed", brain.proposed(s))
            usualSlot(brain, s.id, owner.take(5), 5)?.let { look("Usual set", it) }
        }
        done()
    }

    @Test fun fit() {
        for (i in owner.indices) {
            fitTeam(brain, owner, i, budgetMs = 3000)?.let { look("Fit owner", it.slot) }
            // An empty set, as a new slot.
            val bare = owner.toMutableList().also { it[i] = TeamSlot(owner[i].speciesId, item = owner[i].item?.takeIf { x -> x in brain.megaStones }) }
            fitTeam(brain, bare, i, budgetMs = 3000)?.let { look("Fit empty", it.slot) }
        }
        wholeFit(brain, owner, budgetMs = 3000)!!.let { r -> r.slots.forEach { look("Fit whole team", it) }; legal("Fit whole team", r.slots) }
        for (a in anchors) {
            val team = MetaBrainFixture.usualTeam(*(listOf(a.removeSuffix("mega").removeSuffix("megay")) + PARTNERS).distinct().take(TEAM_SIZE).toTypedArray())
            fitTeam(brain, team, 0, budgetMs = 3000)?.let { look("Fit $a", it.slot) }
        }
        done()
    }

    @Test fun buildTips() {
        for (i in owner.indices) for (team in listOf(owner, owner.toMutableList().also { it[i] = TeamSlot(owner[i].speciesId, item = owner[i].item) })) {
            for ((what, a) in listOf("Tips" to brain.buildFor(team, i), "Rebuild" to brain.rebuildFor(team, i))) {
                val moves = team[i].moves.toMutableList()
                a.changes.forEach { c -> c.replaceIndex?.let { moves[it] = c.moveId } }
                look("$what ${owner[i].speciesId}", team[i].copy(item = null, moves = moves, ability = a.ability, nature = a.nature, sp = a.sp))
            }
        }
        done()
    }

    @Test fun optimizeVsMetaSets() {
        val foes = OptimizeFixtures.top(20)
        for (role in listOf(RoleChoice.AUTO, RoleChoice.OFFENSE, RoleChoice.BALANCED, RoleChoice.SUPPORT)) for (choose in listOf(false, true)) {
            val r = optimizeTeam(data, owner, owner.indices.associateWith { role }, foes, chooseMoves = if (choose) owner.indices.toSet() else emptySet(), usageOf = { brain.builds.usageOf(it) })
            r.team(owner.indices.toSet()).forEach { look("Optimize team $role moves=$choose", it, role == RoleChoice.SUPPORT) }
        }
        for (a in anchors) {
            val slot = GuidedBuild(brain).anchorSlot(a) ?: continue
            val setup = metaSetupFor(data, listOf(slot), 0, chooseMoves = true, usage = brain.builds.usageOf(slot))!!
            optimizeVsMeta(data, setup, foes, SpreadRole.entries)?.plans?.forEach { (role, p) -> look("Optimize Calc $role", applyPlan(slot, p), role != SpreadRole.OFFENSE && role != SpreadRole.BALANCED) }
        }
        done()
    }

    @Test fun madeSpreads() {
        val g = GuidedBuild(brain)
        for (team in listOf(owner) + anchors.mapNotNull { a -> g.anchorSlot(a)?.let { listOf(it) + owner.drop(1) } }) for (i in if (team === owner) owner.indices else 0..0) {
            val goals = spreadGoals(brain, team, i)
            for (pick in listOf(emptyList(), goals.filter { it.state != GoalState.NO }.take(1), goals.filter { it.state != GoalState.NO }.take(3), goals.shuffled(java.util.Random(7)).take(3))) {
                val made = makeSpread(brain, team, i, pick.map { it.goal }) ?: continue
                look("Make spread ${pick.map { it.label }}", team[i].copy(item = null, sp = made.sp))
            }
        }
        done()
    }

    @Test fun improve() {
        val tailwind = MetaBrainFixture.usualTeam("whimsicott", "garchomp", "kingambit", "incineroar", "sneasler", "pelipper")
        for ((label, start) in listOf("owner" to owner, "Tailwind" to brain.sensibleTeam(tailwind))) {
            val r = improveTeam(brain, start, emptySet(), null, budgetMs = 5000) {}
            val end = applyChanges(start, r.changes)
            end.forEachIndexed { i, s -> lookChange("Improve $label", start[i], s) }
            legal("Improve $label", end)
            for (c in r.options) lookChange("Improve option $label ${c.from} -> ${c.to}", end[c.slot], c.apply(end[c.slot]))
            val gaps = checkGaps(brain, start)
            for (f in gaps.gaps.flatMap { it.fixes }) lookChange("Check gaps $label ${f.change.from} -> ${f.change.to}", start[f.change.slot], f.change.apply(start[f.change.slot]))
        }
        done()
    }

    private companion object { val PARTNERS = listOf("whimsicott", "incineroar", "garchomp", "kingambit", "sneasler", "rillaboom") }
}
