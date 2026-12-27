package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.displayName
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test

/**
 * The A/S harness (owner 2026-12-27: Best 6 and Build around must reliably make grade A and S teams). Anchors from the bundled live
 * top 30 (Trick Room, Tailwind, sun, rain, hyper offense), the owner's Mega Meganium and one weak anchor go through [TeamSearch] with
 * today's [TeamScorer]. Strong anchors must reach A, S where reachable; the weak one gets the honest note. Every team is checked as a
 * player would: a coherent speed plan, no fast members under its own Trick Room, no wasted duplicate jobs. The table goes to stdout.
 */
class TeamSearchHarnessTest {
    private val brain = MetaBrainFixture.brain

    private data class Anchor(val id: String, val kind: String, val wantS: Boolean = false)

    private val anchors = listOf(
        Anchor("farigiraf", "Trick Room setter"),
        Anchor("indeedeef", "Trick Room / redirection"),
        Anchor("whimsicott", "Tailwind setter"),
        Anchor("charizardmegay", "Sun (Mega)"),
        Anchor("pelipper", "Rain setter"),
        Anchor("archaludon", "Rain attacker"),
        Anchor("sneasler", "Hyper offense", wantS = true),
        Anchor("rillaboom", "Fake Out pivot"),
        Anchor("kingambit", "Slow attacker"),
        Anchor("incineroar", "Intimidate pivot", wantS = true),
        Anchor("garchomp", "Fast attacker"),
        Anchor("salamencemega", "Mega Tailwind"),
        Anchor("gholdengo", "Special attacker"),
        Anchor("volcarona", "Setup / sun"),
        Anchor("meganiummega", "Owner's Mega Meganium"),
    )

    private fun name(s: TeamSlot) = displayName(data, s.speciesId!!) + if (brain.member(s)?.isMega == true) " (Mega)" else ""

    @Test fun everyStrongAnchorReachesAAndTheWeakOneIsToldWhy() {
        val search = TeamSearch(brain)
        val rows = ArrayList<String>()
        val failures = ArrayList<String>()
        val scores = ArrayList<Double>()
        var slowest = 0L
        var sReached = 0
        for (a in anchors) {
            val r = search.run(SearchConstraints(anchors = listOf(a.id)))
            val best = r.best!!
            scores += best.eval.score
            slowest = maxOf(slowest, r.elapsedMs)
            if (best.eval.grade == Grade.S) sReached++
            rows += "| ${a.id} | ${a.kind} | ${best.eval.grade} | ${"%.1f".format(best.eval.score)} | ${best.plan} | ${best.slots.joinToString(", ") { name(it) }} | ${"%.2f / %.2f".format(r.anchorWins ?: 0.0, r.anchorStrength ?: 0.0)} | ${r.elapsedMs} ms / ${r.evaluated} |"
            if (best.eval.score < Grade.A.min) failures += "${a.id}: ${"%.1f".format(best.eval.score)} (${r.note})"
            if (best.eval.score >= Grade.A.min && r.note != null) failures += "${a.id}: note on an A team: ${r.note}"
            r.teams.forEach { t -> checkAsAPlayer(a.id, t)?.let { failures += it } }
        }
        val weak = search.run(SearchConstraints(anchors = listOf(TeamSearchTest.WEAK_ANCHOR)))
        rows += "| ${TeamSearchTest.WEAK_ANCHOR} | Weak / odd | ${weak.best!!.eval.grade} | ${"%.1f".format(weak.best!!.eval.score)} | ${weak.best!!.plan} | ${weak.best!!.slots.joinToString(", ") { name(it) }} | ${"%.2f / %.2f".format(weak.anchorWins ?: 0.0, weak.anchorStrength ?: 0.0)} | ${weak.elapsedMs} ms / ${weak.evaluated} |"
        val top = topTeamScores()
        println("| Anchor | Kind | Grade | Score | Plan | Team | Wins / strength | Time / evals |")
        println("|---|---|---|---|---|---|---|---|")
        rows.forEach(::println)
        println("Weak anchor note: ${weak.note}")
        println("Search average ${"%.1f".format(scores.average())} over ${scores.size} anchors; S reached ${sReached}; slowest ${slowest} ms")
        println("Top tournament teams (placings 1-4) average ${"%.1f".format(top.average())} over ${top.size} (min ${"%.1f".format(top.min())}, max ${"%.1f".format(top.max())})")
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
        assertTrue("weak anchor note: ${weak.note}", weak.note?.startsWith("Best found with") == true)
        assertTrue("search teams beat the real top teams' average under the same scorer", scores.average() >= top.average())
        assertTrue("S where reachable: ${anchors.filter { it.wantS }.map { it.id }}", sReached >= 1)
    }

    /**
     * Today's Best 6 / Build around on the same anchors, for the report only (set TEAMSEARCH_BASELINE=1): grade, score and time. It
     * builds the whole roster's pool, so it is too slow for every run.
     */
    @Test fun bestSixBaseline() {
        Assume.assumeTrue(System.getenv("TEAMSEARCH_BASELINE") != null)
        val b = MetaBrainFixture.newBrain()
        for (a in anchors) {
            val t0 = System.nanoTime()
            val best = b.bestSix(BestSixOptions(ownedOnly = false, anchor = a.id))
            println("baseline | ${a.id} | ${best.score.grade} | ${"%.1f".format(best.score.total)} | ${best.slots.joinToString(", ") { name(it) }} | ${(System.nanoTime() - t0) / 1_000_000} ms |")
        }
    }

    /** A VGC player's read of one team: null when it looks like a real team, else what is wrong. */
    private fun checkAsAPlayer(anchor: String, t: FoundTeam): String? {
        val ms = brain.membersOf(t.slots)
        val names = t.slots.joinToString(", ") { name(it) }
        val tr = ms.any { Role.TRICK_ROOM in it.roles }
        val tw = ms.any { Role.TAILWIND in it.roles }
        val plan = speedPlan(ms)
        return when {
            ms.count { Role.FAKE_OUT in it.roles } > 1 -> "$anchor: two Fake Out users: $names"
            ms.count { Role.REDIRECTION in it.roles } > 1 -> "$anchor: two redirectors: $names"
            ms.count { Job.ATTACKER in jobsOf(it) } < 3 -> "$anchor: fewer than 3 attackers: ${jobsLine(data, t.slots)}"
            tr && tw -> "$anchor: Trick Room and Tailwind on one team: $names"
            tr && plan != SpeedPlan.TRICK_ROOM -> "$anchor: a Trick Room setter without slow members to use it: $names"
            plan == SpeedPlan.TRICK_ROOM && ms.any { Role.TRICK_ROOM !in it.roles && it.planSpeed >= TRICK_ROOM_TOO_FAST } -> "$anchor: fast member under its own Trick Room: $names"
            ms.count { Role.TAILWIND in it.roles } > 1 -> "$anchor: two Tailwind setters: $names"
            weatherWar(ms) -> "$anchor: two weathers: $names"
            else -> null
        }
    }

    /** Two weather abilities: a war, or a wasted second setter. */
    private fun weatherWar(ms: List<Member>): Boolean = ms.count { FIELD_SETTER_ABILITIES[it.ability]?.weather == true } > 1

    private fun topTeamScores(): List<Double> = MetaBrainFixture.tournaments.tournaments.flatMap { t -> t.teams.filter { it.placing <= 4 } }
        .map { it.slots }.filter { s -> s.count { it.speciesId != null } == 6 && s.all { it.speciesId == null || it.speciesId in data.speciesById } }
        .map { brain.score(it).total }
}
