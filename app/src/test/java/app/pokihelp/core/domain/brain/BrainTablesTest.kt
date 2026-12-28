package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrainTablesTest {
    private fun moves(vararg ids: Collection<String>) = ids.flatMap { it }.toSet()

    @Test fun everyMoveIdIsInTheDataWithTheRightKind() {
        val all = moves(
            PROTECT_MOVES, REDIRECT_MOVES, SPEED_CONTROL.keys, SPEED_DROP_MOVES, PARALYSIS_MOVES, PRANKSTER_SPEED_MOVES, FIELD_SETTER_MOVES.keys,
            FIELD_USER_MOVES.keys, SETUP_MOVES, PIVOT_MOVES, RECHARGE_MOVES, SCREEN_MOVES, VARIABLE_POWER, STATUS_SPREADERS, TAUNT_MOVES, listOf(FAKE_OUT),
            SWITCH_MOVES, MORE_SPEED_DROPS, HEAL_MOVES, ALLY_MOVES, DISRUPT_MOVES,
        )
        assertEquals(emptySet<String>(), all - data.movesById.keys)
        (PROTECT_MOVES + REDIRECT_MOVES + SETUP_MOVES + SCREEN_MOVES + FIELD_SETTER_MOVES.keys).forEach { assertEquals(it, "Status", data.movesById.getValue(it).category) }
        VARIABLE_POWER.forEach { assertEquals(it, 0, data.movesById.getValue(it).power) }
        RECHARGE_MOVES.forEach { assertTrue(it, data.movesById.getValue(it).power > 0) }
        listOf("icywind", "electroweb").forEach { assertTrue(data.movesById.getValue(it).target in SPREAD_TARGETS) }
        assertTrue(data.movesById.getValue("bulldoze").target in SPREAD_TARGETS)
        assertEquals(3, data.movesById.getValue(FAKE_OUT).priority)
    }

    @Test fun everyAbilityAndItemIdIsInTheData() {
        val abilities = FIELD_SETTER_ABILITIES.keys + FIELD_USER_ABILITIES.keys + REDIRECT_ABILITIES + INTIMIDATE_PROOF + INTIMIDATE_PUNISHERS +
            POWER_BONUS.keys + ALLY_ABILITIES + INTIMIDATE
        assertEquals(emptySet<String>(), abilities - data.abilitiesById.keys)
        assertEquals(emptySet<String>(), ADVISED_ITEMS - data.itemsById.keys)
        assertEquals(18, RESIST_BERRY.size)
        assertTrue(ADVISED_ITEMS.none { it in data.notInChampionsItems })
    }

    @Test fun incineroarHasFakeOutAndIntimidate() {
        val m = memberFacts(data, mon("incineroar", "fakeout", "flareblitz", "partingshot", "protect", ability = "intimidate"))!!
        assertTrue(Role.FAKE_OUT in m.roles)
        assertTrue(Role.INTIMIDATE in m.roles)
        assertTrue(Role.PROTECT in m.roles)
        assertTrue("one attack besides Fake Out", Role.SUPPORT in m.roles)
        assertTrue(m.physical)
    }

    @Test fun aMegaStoneMakesTheMegaWithItsAbility() {
        val m = memberFacts(data, mon("charizard", "heatwave", item = "charizarditey"))!!
        assertEquals("charizardmegay", m.form.id)
        assertEquals("drought", m.ability)
        assertEquals(1.0, m.sets[FieldKind.SUN]!!, 0.0)
        assertTrue(m.isMega)
        assertTrue(Role.WEATHER in m.roles)
        assertTrue("Fire STAB attacker uses sun", (m.uses[FieldKind.SUN] ?: 0.0) > 0)
        val plain = memberFacts(data, mon("charizard", "heatwave"))!!
        assertEquals("charizard", plain.form.id)
        assertFalse(plain.isMega)
    }

    @Test fun levitateCountsInTheMultipliersAndTrickRoomAndScarfInSpeedSources() {
        val rotom = memberFacts(data, mon("rotomwash", "thunderbolt", item = "choicescarf"))!!
        assertEquals(0.0, rotom.takesFrom("Ground"), 0.0)
        assertTrue(rotom.speedSources.single().item)
        val hat = memberFacts(data, mon("hatterene", "trickroom"))!!
        assertTrue(hat.speedSources.single().trickRoom)
        assertTrue(hat.slow)
        val whimsi = memberFacts(data, mon("whimsicott", "tailwind", ability = "prankster"))!!
        assertEquals(1.2, whimsi.speedSources.single().credit, 1e-9)
    }

    @Test fun cleaningAnOwnedBuildDropsWhatTheDataDoesNotAllow() {
        val dirty = mon("garchomp", "earthquake", "icebeam", "notamove", item = "notanitem", ability = "levitate", sp = Stats(32, 32, 32, 0, 0, 0))
        val (slot, notes) = cleanBuild(data, dirty)
        assertEquals(listOf("earthquake", null, null, null), slot.moves)
        assertEquals("sandveil", slot.ability)
        assertEquals(66, slot.sp.total)
        assertEquals(null, slot.item)
        assertTrue(notes.any { it.text == "Skipped Ice Beam: not learnable in this data" })
        assertTrue(notes.all { it.tone == Tone.INFO })
        assertEquals(5, notes.size)
        // The brain's owned pool uses the cleaned build and keeps the notes; the two moves cleaning dropped get a replacement
        // (Dragon Claw, not Outrage: the app adds no move that locks its user in unless players run it).
        val b = BrainFixtures.fresh(owned = listOf(OwnedEntry("garchomp", listOf(OwnedBuild("b", "Odd", dirty)))))
        val e = b.ownedPool.single()
        assertEquals(slot.copy(moves = listOf("earthquake", "dragonclaw", "rockslide", null)), e.candidate.slot)
        assertEquals(notes + Reason("fill:moves", "Added Dragon Claw and Rock Slide in their places"), e.notes)
        assertEquals("Odd", e.candidate.buildLabel)
    }
}
