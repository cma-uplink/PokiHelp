package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.data
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveKindsTest {
    private fun move(id: String) = data.movesById.getValue(id)

    @Test fun kindsComeFromDataAndShortLists() {
        assertEquals(setOf(MoveKind.TRICK_ROOM, MoveKind.SPEED_CONTROL), MoveKinds.of(move("trickroom")))
        assertEquals(setOf(MoveKind.TAILWIND, MoveKind.SPEED_CONTROL), MoveKinds.of(move("tailwind")))
        assertEquals(setOf(MoveKind.FAKE_OUT, MoveKind.PRIORITY), MoveKinds.of(move("fakeout")))
        assertEquals(setOf(MoveKind.PROTECT), MoveKinds.of(move("protect")))
        assertEquals(setOf(MoveKind.IMPRISON), MoveKinds.of(move("imprison")))
        assertEquals(setOf(MoveKind.REDIRECT), MoveKinds.of(move("followme")))
        assertEquals(setOf(MoveKind.SPEED_CONTROL, MoveKind.STAT_DROP), MoveKinds.of(move("icywind")))
        assertEquals(setOf(MoveKind.TERRAIN), MoveKinds.of(move("psychicterrain")))
        assertEquals(setOf(MoveKind.WEATHER), MoveKinds.of(move("raindance")))
        assertTrue(MoveKind.PRIORITY in MoveKinds.of(move("suckerpunch"))); assertTrue(MoveKind.PIVOT in MoveKinds.of(move("uturn")))
        assertEquals(emptySet<MoveKind>(), MoveKinds.of(move("dragonpulse")))
    }

    @Test fun roleMovesByFormat() {
        listOf("trickroom", "tailwind", "fakeout", "imprison").forEach {
            assertTrue(it, MoveKinds.isRoleMove(move(it), true)); assertTrue(it, MoveKinds.isRoleMove(move(it), false))
        }
        listOf("followme", "ragepowder", "helpinghand", "protect", "detect").forEach {
            assertTrue(it, MoveKinds.isRoleMove(move(it), true)); assertFalse(it, MoveKinds.isRoleMove(move(it), false))
        }
        listOf("dragonpulse", "icywind", "uturn").forEach { assertFalse(it, MoveKinds.isRoleMove(move(it), true)) }
    }

    @Test fun everyListedIdIsInTheData() = assertEquals(emptySet<String>(), MoveKinds.listedIds - data.movesById.keys)
}
