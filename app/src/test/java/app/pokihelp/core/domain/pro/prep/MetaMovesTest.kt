package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.data
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.ownerTeam
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.top
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * S4 and S5 (owner 2026-12-27): Optimize vs meta picks the moveset with the spread, keeps the jobs a set is there for, says why each
 * move changed and what it gives up; every "best" surface reads one setup and one team judge.
 */
class MetaMovesTest {
    private val brain by lazy { BrainFixtures.usageBrain() }
    private val threats by lazy { top(20) }
    private fun usage(slot: app.pokihelp.core.data.TeamSlot) = brain.builds.usageOf(slot)

    /** The owner's worked check: Mega Meganium as Balanced and Clawitzer as Hyper offense, Top 20, moves picked. */
    private val worked by lazy {
        optimizeTeam(
            data, ownerTeam, mapOf(0 to RoleChoice.BALANCED, 1 to RoleChoice.OFFENSE), threats,
            chooseMoves = setOf(0, 1), usageOf = ::usage, teamScore = { brain.score(it).total },
        )
    }

    @Test fun workedCheckMeganiumAndClawitzer() {
        val before = brain.score(ownerTeam).total
        val after = brain.score(worked.team(worked.members.filter { it.changed }.map { it.slot }.toSet())).total
        File("build").mkdirs()
        File("build/survive-worked-s4.txt").writeText(
            "Team score before ${"%.2f".format(before)}, after ${"%.2f".format(after)}\n\n" + worked.members.joinToString("\n\n") { m ->
                "${m.name} [${m.role.label}] moves ${m.before.moves} -> ${m.after.moves}\n  " +
                    m.changes.joinToString("\n  ") { (k, v) -> "$k: ${v.first} -> ${v.second}" } + "\n  " +
                    m.after.moveChanges.joinToString("\n  ") { app.pokihelp.feature.calc.moveChangeLine(it) } +
                    "\n  ${beforeAfterLine(m, worked.top)}\n  ${m.loses ?: "Loses: nothing"}\n  team ${m.teamScore}\n  note ${m.scoreNote}"
            },
        )
        worked.members.forEach { m ->
            val moves = m.after.moves
            assertEquals("${m.name}: four moves $moves", 4, moves.size)
            assertEquals("${m.name}: no repeats", moves.size, moves.toSet().size)
            // Protect stays on a doubles set.
            assertTrue("${m.name} keeps Protect: $moves", "protect" in moves)
            // A change never lowers the team score unless the note says the role asked for it.
            m.teamScore?.let { (b, a) -> assertTrue("${m.name}: team ${b} -> ${a} ${m.scoreNote}", a >= b - 1e-6 || m.scoreNote != null) }
        }
    }

    @Test fun pickedMovesAreLegalAndKeepTheJobs() {
        val grimm = optimizeTeam(data, ownerTeam, mapOf(2 to RoleChoice.SUPPORT, 3 to RoleChoice.SUPPORT), threats, chooseMoves = setOf(2, 3), usageOf = ::usage)
        grimm.members.forEach { m ->
            val learn = app.pokihelp.feature.teams.battleSpecies(data, ownerTeam[m.slot])!!.let { f ->
                if (f.isMega) data.speciesById.getValue(app.pokihelp.feature.teams.megaTeamForm(data, f)) else f
            }.learnset.toSet()
            m.after.moves.forEach { assertTrue("${m.name}: $it learnable", it in learn) }
        }
        val g = grimm.members.first { it.slot == 2 }.after.moves
        assertTrue("Grimmsnarl keeps Fake Out and Parting Shot: $g", "fakeout" in g && "partingshot" in g)
        val f = grimm.members.first { it.slot == 3 }.after.moves
        assertTrue("Farigiraf keeps Trick Room, Protect and Helping Hand: $f", "trickroom" in f && "protect" in f && "helpinghand" in f)
        assertFalse("never Tailwind on a Trick Room team: $f $g", "tailwind" in f || "tailwind" in g)
    }

    @Test fun keepMyMovesKeepsTheMoves() {
        val r = optimizeTeam(data, ownerTeam, mapOf(1 to RoleChoice.OFFENSE), threats)
        assertEquals(ownerTeam[1].moves.filterNotNull(), r.members.single().after.moves)
        assertTrue(r.members.single().after.moveChanges.isEmpty())
    }

    @Test fun pickedMovesNeverDoWorseOnTheRoleThanTheKeptOnes() {
        for (i in listOf(0, 1, 4, 5)) for (role in listOf(SpreadRole.OFFENSE, SpreadRole.BALANCED)) {
            val keep = metaSetupFor(data, ownerTeam, i)!!
            val pick = keep.copy(chooseMoves = true, usage = usage(ownerTeam[i]))
            val a = optimizeVsMeta(data, keep, threats, setOf(role))!!.plans.getValue(role)
            val b = optimizeVsMeta(data, pick, threats, setOf(role))!!.plans.getValue(role)
            assertTrue("slot $i $role: picked ${b.moves} vs kept ${a.moves}", roleBetter(role, b, a) >= 0)
        }
    }

    @Test fun everyChangedMoveSaysWhy() {
        worked.members.flatMap { it.after.moveChanges }.forEach { c ->
            assertTrue("reason for $c", c.reason.isNotBlank())
            assertFalse("no win % in $c", "win" in c.reason.lowercase())
        }
    }

    /** S5: the calc's Optimize and the team's Optimize read one setup, so the same member and Top N give the same best set. */
    @Test fun calcAndTeamOptimizeAgree() {
        val i = 1
        val lone = listOf(ownerTeam[i])
        val team = optimizeTeam(data, lone, mapOf(0 to RoleChoice.OFFENSE), threats, chooseMoves = setOf(0), usageOf = ::usage)
            .members.single().after
        val setup = metaSetupFor(data, lone, 0, chooseMoves = true, usage = usage(ownerTeam[i]))!!
        val calc = optimizeVsMeta(data, setup, threats, app.pokihelp.feature.calc.CALC_META_ROLES)!!.plans.getValue(SpreadRole.OFFENSE)
        assertEquals(team.nature, calc.nature)
        assertEquals(team.sp, calc.sp)
        assertEquals(team.item, calc.item)
        assertEquals(team.moves, calc.moves)
        // And the calc's own path from a calc side made from that slot.
        val side = setup.me
        val format = OptimizeFixtures.usage
        val viaCalc = app.pokihelp.feature.calc.calcMetaSetup(data, app.pokihelp.feature.calc.CalcInputs(side, OptimizeFixtures.zard), format, keepMoves = false, usage = usage(ownerTeam[i]))
        val c2 = optimizeVsMeta(data, viaCalc, threatSets(format, data, 20), setOf(SpreadRole.OFFENSE))!!.plans.getValue(SpreadRole.OFFENSE)
        assertEquals(Triple(team.nature, team.sp, team.item), Triple(c2.nature, c2.sp, c2.item))
        assertEquals(team.moves, c2.moves)
    }

    /** A move that hits three times in ten is no plan: Camerupt learns Fissure and must not be told to run it (owner: suggestions make VGC sense). */
    @Test fun noRoleSuggestsAOneHitKoMove() {
        val side = OptimizeFixtures.camerupt
        assertTrue("fissure" in data.speciesById.getValue("camerupt").learnset)
        val setup = app.pokihelp.feature.calc.calcMetaSetup(data, app.pokihelp.feature.calc.CalcInputs(side, OptimizeFixtures.zard), OptimizeFixtures.usage, keepMoves = false)
        val r = optimizeVsMeta(data, setup, threats, app.pokihelp.feature.calc.CALC_META_ROLES)!!
        for ((role, plan) in r.plans) assertTrue("$role ${plan.moves}", plan.moves.none { it in app.pokihelp.core.domain.damage.OHKO_MOVES })
    }

    /** Focus Punch fails when its user is hit first, which two foes nearly always manage: no engine offers it to a Pokémon whose players don't run it. */
    @Test fun aMoveThatOftenFailsIsNotSuggested() {
        val unreliable = app.pokihelp.core.domain.brain.UNRELIABLE_MOVES
        for (id in listOf("incineroar", "rillaboom")) {
            val species = data.speciesById.getValue(id)
            assertTrue(id, "focuspunch" in species.learnset)
            assertTrue(id, brain.builds.learnable(species).none { it.id in unreliable })
        }
    }

    /**
     * S5, one judge: on Auto, team Optimize never offers a set that lowers the team score (the brain's TeamScorer, the score Fit
     * climbs); a member it would lower stays as it is and says why.
     */
    @Test fun autoNeverLowersTheTeamScore() {
        val r = optimizeTeam(
            data, ownerTeam, (0..5).associateWith { RoleChoice.AUTO }, threats,
            chooseMoves = (0..5).toSet(), usageOf = ::usage, teamScore = { brain.score(it).total },
        )
        val before = brain.score(ownerTeam).total
        for (m in r.members) {
            val one = brain.score(r.team(if (m.changed) setOf(m.slot) else emptySet())).total
            assertTrue("${m.name}: ${"%.2f".format(before)} -> ${"%.2f".format(one)} ${m.scoreNote}", one >= before - 1e-6)
            if (!m.changed && m.teamScore != null) assertTrue("${m.name} says why it stays", m.scoreNote != null)
        }
    }
}
