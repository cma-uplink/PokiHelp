package app.pokihelp.core.domain.brain

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pivot spec 3: Best 6 / Build around reach grade A or better for anchors from the live top 30: Trick Room, Tailwind, sun and rain
 * anchors, plus the owner's Mega Meganium. Prints each team with its grade and the picks' switch-in lines for the report.
 */
class BestSixGradeTest {
    private val brain by lazy { MetaBrainFixture.brainAt(SCORED_THREATS) }
    private val anchors = listOf(
        "farigiraf", "indeedeef", "whimsicott", "charizardmegay", "torkoal", "pelipper", "archaludon",
        "sneasler", "rillaboom", "kingambit", "incineroar", "garchomp", "meganiummega",
    )

    @Test fun anchorsReachGradeA() {
        val below = ArrayList<String>()
        val seen = HashMap<String, Int>()
        for (anchor in anchors) {
            val t0 = System.nanoTime()
            val best = brain.bestSix(BestSixOptions(ownedOnly = false, anchor = anchor))
            val ms = (System.nanoTime() - t0) / 1_000_000
            println("== $anchor: ${best.score.grade} ${"%.1f".format(best.score.total)} ${best.slots.map { it.speciesId }} ($ms ms)${best.note?.let { " note: $it" } ?: ""}")
            best.members.forEach { p -> p.reasons.filter { it.key == "pick:switch" }.forEach { println("   ${p.candidate.slot.speciesId}: ${it.text}") } }
            best.alternatives.forEach { a -> println("   other core: ${a.score.grade} ${"%.1f".format(a.score.total)} ${a.slots.map { it.speciesId }}") }
            // Three clearly different cores (coordinator 2026-12-27): any two share at most three members.
            val all = listOf(best) + best.alternatives
            for (x in all.indices) for (y in x + 1 until all.size) {
                val shared = all[x].slots.count { s -> all[y].slots.any { it.speciesId == s.speciesId } }
                assertTrue("$anchor: cores $x and $y share $shared", shared <= 3)
            }
            all.flatMap { t -> t.slots.mapNotNull { it.speciesId } }.forEach { seen[it] = (seen[it] ?: 0) + 1 }
            if (best.score.total < Grade.A.min) below += "$anchor ${"%.1f".format(best.score.total)}"
            // S means it beats real top teams: an S team's Top teams match value is at least the top teams' median.
            all.filter { it.score.grade == Grade.S }.forEach { t ->
                val p = t.score.parts.first { it.part == Part.META_TEAMS }
                assertTrue("$anchor S with Top teams ${p.points}/${p.max}", p.points / p.max >= S_META_PROOF)
            }
        }
        println("most used across all cores: ${seen.entries.sortedByDescending { it.value }.take(8).joinToString { "${it.key} ${it.value}" }}")
        assertTrue("below A: $below", below.isEmpty())
    }

    /** A weak anchor carried by its partners never reads as a plain grade: the honest note names it (ruling 3), whichever engine won. */
    @Test fun aWeakAnchorGetsTheHonestNote() {
        val best = brain.bestSix(BestSixOptions(ownedOnly = false, anchor = "watchog"))
        println("watchog: ${best.score.grade} ${"%.1f".format(best.score.total)} ${best.slots.map { it.speciesId }} note: ${best.note}")
        assertTrue(best.note.toString(), best.note?.startsWith("Best found with Watchog: ") == true)
    }

    /**
     * Other picks per slot (coordinator 2026-12-27: every slot listed the same three meta Pokémon): each slot keeps picks that do the
     * replaced member's job, so the Trick Room setter's slot offers another setter and the lists differ from slot to slot.
     */
    @Test fun otherPicksDifferPerSlotAndKeepTheJob() {
        val team = brain.bestSix(BestSixOptions(ownedOnly = false, anchor = "farigiraf"))
        val picks = team.slots.indices.map { i -> app.pokihelp.feature.teams.brainui.otherPicks(brain, team, i, emptySet(), ownedOnly = false) }
        val lists = picks.map { l -> l.map { it.speciesId } }
        lists.forEachIndexed { i, l -> println("slot $i ${team.slots[i].speciesId}: $l") }
        assertTrue(lists.toString(), lists.map { it.take(3).toSet() }.distinct().size > 1)
        brain.membersOf(team.slots).forEachIndexed { i, m ->
            if (Role.TRICK_ROOM in m.roles && picks[i].isNotEmpty())
                assertTrue("slot $i: ${lists[i]}", picks[i].any { p -> brain.member(p.candidate.slot)?.let { Role.TRICK_ROOM in it.roles } == true })
        }
    }
}
