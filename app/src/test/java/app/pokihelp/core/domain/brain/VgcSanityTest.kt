package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.feature.teams.battleSpecies
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * VGC sanity (owner 2026-12-26 "u dont know why u doing"): Improve team on four archetypes (the owner's Trick Room team, a Sun hyper
 * offense team, a Tailwind team, a balance team) never suggests what a player would laugh at. No suggestion removes the only setter of
 * the team's speed mode or the Mega without a same-job replacement, puts a fast Pokémon into Trick Room, gives a reason line without a
 * named foe and a calc fact, or names a foe move outside that foe's live top moves.
 */
class VgcSanityTest {
    private val brain = MetaBrainFixture.brain
    private val calcWords = listOf("HKO", "Outspeeds", "Survives", "Moves before", "Minimum Speed")
    private val moveNames by lazy { data.movesById.values.map { it.name }.filter { it.length > 3 }.sortedByDescending { it.length } }

    private fun mega(s: TeamSlot) = battleSpecies(data, s)?.isMega == true

    private fun check(label: String, team: List<TeamSlot>, owned: List<String> = emptyList()): Improvement {
        val b = if (owned.isEmpty()) brain else MetaBrainFixture.newBrain(owned.map { OwnedEntry(it) })
        val r = improveTeam(b, team, emptySet(), null, budgetMs = 6000) {}
        println("== $label: ${"%.1f".format(r.before)} -> ${"%.1f".format(r.after)} | ${r.plan}")
        println("   jobs: ${jobsLine(data, team)}")
        r.verdict?.let { println("   verdict: $it") }
        val end = applyChanges(team, r.changes)
        val suggestions = r.changes.map { it to team } + r.options.map { it to end }
        for ((c, base) in suggestions) {
            println("   ${if (base === team) "change" else "option"} ${c.who}: ${c.from} -> ${c.to} (${"%+.1f".format(c.gain)}) ${c.source ?: ""}")
            c.reason.lines().forEach { println("      $it") }
            val next = base.toMutableList().also { it[c.slot] = c.apply(base[c.slot]) }
            val ms = b.membersOf(base)
            val out = b.member(base[c.slot])!!
            val inc = b.member(next[c.slot])!!
            val trickRoomTeam = ms.any { Role.TRICK_ROOM in it.roles } && ms.none { Role.TAILWIND in it.roles }
            val tailwindTeam = ms.any { Role.TAILWIND in it.roles } && ms.none { Role.TRICK_ROOM in it.roles }
            if (mega(base[c.slot])) assertTrue("$label: the Mega stays a Mega: ${c.to}", mega(next[c.slot]))
            for (role in listOf(Role.TRICK_ROOM, Role.TAILWIND)) {
                val mode = if (role == Role.TRICK_ROOM) trickRoomTeam else tailwindTeam
                if (mode && role in out.roles && ms.count { role in it.roles } == 1) assertTrue("$label: ${out.name} is the only ${role.label} setter", role in inc.roles)
            }
            if (trickRoomTeam && out.id != inc.id) assertTrue("$label: ${inc.name} is fast on a Trick Room team", inc.planSpeed <= SLOW_BASE_SPEED || Role.TRICK_ROOM in inc.roles)
            val lines = c.reason.lines()
            assertTrue("$label: the last line is the cost: ${c.reason}", lines.last().startsWith("Loses:"))
            for (line in lines.dropLast(1).filterNot { it.startsWith("Trades Mega") || it.startsWith("Keeps ") }) {
                val foes = b.threats.filter { it.name in line }
                assertTrue("$label: names a foe: $line", foes.isNotEmpty())
                assertTrue("$label: a calc fact: $line", calcWords.any { it in line })
                // Every move named is the team's own or a live top move of the foe named.
                val ours = next.flatMap { it.moves.filterNotNull() }.mapNotNull { data.movesById[it]?.name }.toSet()
                var rest = line
                for (name in moveNames) {
                    if (!Regex("""\b${Regex.escape(name)}\b""").containsMatchIn(rest)) continue
                    rest = rest.replace(name, "")
                    if (name in ours) continue
                    assertTrue("$label: $name is a live move of ${foes.map { it.name }}: $line", foes.any { th -> th.damaging.any { it.name == name && liveMove(b, th, it.id) } })
                }
            }
        }
        if (r.changes.isNotEmpty()) assertTrue(heldBackLine(r.heldBack, false)?.startsWith("With these changes") ?: true)
        assertTrue("$label: never empty", r.changes.isNotEmpty() || r.options.isNotEmpty() || r.verdict != null)
        return r
    }

    @Test fun theOwnersTrickRoomTeam() {
        val team = ImproveOwnerTeamTest.ownerTeam
        val r = check("owner Trick Room", team, team.map { it.speciesId!! })
        val end = applyChanges(team, r.changes)
        assertTrue("Farigiraf and Meganium stay", end[0].speciesId == "meganium" && end[3].speciesId == "farigiraf")
        val all = r.changes + r.options
        assertTrue("a suggestion keeps Farigiraf and Meganium, or an honest verdict", all.any { it.slot != 0 && it.slot != 3 } || r.verdict != null)
        assertFalse("no option swaps out Farigiraf", r.options.any { it.slot == 3 && it.apply(end[3]).speciesId != "farigiraf" })
    }

    @Test fun aSunHyperOffenseTeam() {
        val team = MetaBrainFixture.usualTeam("dragapult", "charizard", "sneasler", "basculegion", "rillaboom", "kingambit")
            .map { if (it.speciesId == "charizard") it.copy(item = "charizarditey") else it }
        check("sun hyper offense (27-0)", team)
    }

    @Test fun aTailwindTeam() {
        val team = MetaBrainFixture.usualTeam("whimsicott", "salamence", "sneasler", "kingambit", "garchomp", "basculegion")
            .map { if (it.speciesId == "salamence") it.copy(item = "salamencite") else it }
        assertTrue("whimsicott".let { id -> "tailwind" in team.first { it.speciesId == id }.moves })
        check("Tailwind", team)
    }

    @Test fun aBalanceTeam() {
        val team = MetaBrainFixture.usualTeam("incineroar", "rillaboom", "archaludon", "milotic", "gholdengo", "floetteeternal")
            .map { if (it.speciesId == "floetteeternal") it.copy(item = "floettite") else it }
        check("balance", team)
    }
}
