package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.speedPlan
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.data
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.ownerTeam
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures.top
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Optimize vs meta on the team screen (owner 2026-12-27), on the owner's Trick Room team: sensible Auto roles, supports with no
 * attacking points, Trick Room members at minimum Speed, the roles ordered as their names say, Item Clause across the team, and a
 * preview that applies only the ticked members.
 */
class TeamOptimizeTest {
    private val threats by lazy { top(20) }
    private val all = (0..5).toList()
    private val auto by lazy { optimizeTeam(data, ownerTeam, all.associateWith { RoleChoice.AUTO }, threats) }

    @Test fun ownerTeamGetsSensibleAutoRoles() {
        val ms = ownerTeam.map { memberFacts(data, it)!! }
        val plan = speedPlan(ms)
        assertEquals(SpeedPlan.TRICK_ROOM, plan)
        val roles = ms.map { autoRole(it, plan) }
        File("build").mkdirs()
        File("build/team-optimize-roles.txt").writeText(
            ms.zip(roles).joinToString("\n") { (m, r) -> "${m.name}: ${r.role.label} (${r.why})" } + "\n\n" +
                auto.members.joinToString("\n\n") { m ->
                    "${m.name} [${m.role.label}]\n  " + m.changes.joinToString("\n  ") { (k, v) -> "$k: ${v.first} -> ${v.second}" } +
                        "\n  ${beforeAfterLine(m, auto.top)}\n  ${m.loses ?: "Loses: nothing"}\n  notes ${m.notes}"
                },
        )
        assertEquals(SpreadRole.OFFENSE, roles[0].role) // Mega Meganium: the Mega, attacker
        assertTrue(roles[1].role in setOf(SpreadRole.OFFENSE, SpreadRole.BALANCED)) // Clawitzer
        assertEquals(SpreadRole.SUPPORT, roles[2].role) // Grimmsnarl: Fake Out, screens
        assertEquals(SpreadRole.SUPPORT, roles[3].role) // Farigiraf: sets Trick Room
        assertEquals("sets Trick Room", roles[3].why)
        assertTrue(roles[4].role in setOf(SpreadRole.OFFENSE, SpreadRole.BALANCED)) // Heatran
        assertTrue(roles[5].role in setOf(SpreadRole.OFFENSE, SpreadRole.BALANCED)) // Swampert
    }

    @Test fun supportsPutNothingInAttack() {
        auto.members.filter { it.role == SpreadRole.SUPPORT }.forEach { m ->
            assertEquals("${m.name}: Atk", 0, m.after.sp.atk)
            assertEquals("${m.name}: SpA", 0, m.after.sp.spa)
        }
    }

    @Test fun trickRoomMembersGetMinimumSpeed() {
        val ms = ownerTeam.map { memberFacts(data, it)!! }
        val plan = speedPlan(ms)
        auto.members.forEach { m ->
            if (memberSpeed(ms[m.slot], plan) == MetaSpeed.TRICK_ROOM) {
                assertEquals("${m.name}: 0 Speed", 0, m.after.sp.spe)
                assertTrue("${m.name}: no +Speed nature", m.after.nature.plus != Stat.SPE)
            }
        }
    }

    @Test fun itemsPickedForTheirEffectStay() {
        // Heatran's Air Balloon, Grimmsnarl's Light Clay and Farigiraf's Colbur Berry do things the counts can't see.
        val after = auto.team(auto.members.map { it.slot }.toSet())
        assertEquals("airballoon", after[4].item)
        assertEquals("lightclay", after[2].item)
        assertEquals("colburberry", after[3].item)
        assertEquals("meganiumite", after[0].item)
    }

    @Test fun itemClauseHoldsAcrossTheTeam() {
        val after = auto.team(auto.members.map { it.slot }.toSet())
        assertNull(improveClash(data, after, ownerTeam))
        val items = after.mapNotNull { it.item }
        assertEquals("no two hold the same item: $items", items.size, items.toSet().size)
        // Clawitzer runs Protect: its Choice Specs can't stay.
        assertTrue(after[1].item?.startsWith("choice") != true)
    }

    @Test fun rolesOrderAsTheirNamesSay() {
        fun run(choice: RoleChoice) = optimizeTeam(data, ownerTeam, mapOf(4 to choice, 5 to choice), threats).members.associateBy { it.slot }
        val o = run(RoleChoice.OFFENSE)
        val b = run(RoleChoice.BALANCED)
        val d = run(RoleChoice.DEFENSIVE)
        val s = run(RoleChoice.STALL)
        for (slot in listOf(4, 5)) {
            val name = o.getValue(slot).name
            assertTrue("$name: Hyper offense beats ≥ Balanced", o.getValue(slot).after.beaten >= b.getValue(slot).after.beaten)
            assertTrue("$name: Balanced survives ≥ Hyper offense", b.getValue(slot).after.notOhkod >= o.getValue(slot).after.notOhkod)
            assertTrue("$name: Defensive survives ≥ Balanced", d.getValue(slot).after.notOhkod >= b.getValue(slot).after.notOhkod)
            assertTrue("$name: Stall survives 2 hits ≥ Balanced", s.getValue(slot).after.notTwoHkod >= b.getValue(slot).after.notTwoHkod)
        }
    }

    @Test fun previewAppliesOnlyTickedMembers() {
        val changed = auto.members.filter { it.changed }.map { it.slot }
        assertTrue("something to preview", changed.size >= 2)
        val keep = changed.first()
        val next = auto.team(setOf(keep))
        next.forEachIndexed { i, s ->
            if (i == keep) assertTrue("ticked member changed", s != ownerTeam[i])
            else assertEquals("unticked member untouched", ownerTeam[i], s)
        }
        // Never the moves.
        next.zip(ownerTeam).forEach { (a, b) -> assertEquals(b.moves, a.moves); assertEquals(b.ability, a.ability) }
        assertEquals(ownerTeam, auto.team(emptySet()))
    }

    @Test fun anImmuneFoeReadsImmune() {
        // Farigiraf's only attack is Psychic: into Kingambit it does nothing, and the row says so instead of "0–0%".
        val fari = auto.members.first { it.slot == 3 }
        val row = fari.after.rows.first { it.speciesId == "kingambit" }
        assertEquals(0.0, row.myMax, 0.0)
        assertTrue(row.text, row.text.startsWith("Kingambit is immune to its attacks"))
    }

    @Test fun onlyChosenMembersRun() {
        val r = optimizeTeam(data, ownerTeam, mapOf(1 to RoleChoice.AUTO), threats)
        assertEquals(listOf(1), r.members.map { it.slot })
    }

}
