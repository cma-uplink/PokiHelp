package app.pokihelp.core.domain.damage

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The battle-mechanics rules files (item 1, 2026-12-26): one rule per mechanic, as every feature reads it. */
class MechanicsRulesTest {
    private val data = RealData.data
    private fun move(id: String) = data.movesById.getValue(id)

    @Test fun fakeOutStops() {
        assertNull(fakeOutStop("intimidate", listOf("Dragon", "Ground"), "roughskin", null))
        assertEquals(FakeOutStop.NOT_FIRST_TURN, fakeOutStop(null, listOf("Dragon"), null, null, firstTurn = false))
        assertEquals(FakeOutStop.GHOST, fakeOutStop("intimidate", listOf("Ghost", "Poison"), "cursedbody", null))
        // Scrappy hits Ghost types; Pixilate makes it a Fairy move.
        assertNull(fakeOutStop("scrappy", listOf("Ghost", "Poison"), "cursedbody", null))
        assertNull(fakeOutStop("pixilate", listOf("Ghost", "Poison"), "cursedbody", null))
        assertEquals(FakeOutStop.PRIORITY_BLOCK, fakeOutStop(null, listOf("Normal", "Psychic"), "armortail", null))
        assertEquals(FakeOutStop.PRIORITY_BLOCK, fakeOutStop(null, listOf("Dragon"), null, null, targetAllyAbility = "queenlymajesty"))
        assertEquals(FakeOutStop.PRIORITY_BLOCK, fakeOutStop(null, listOf("Dragon"), null, null, terrain = Terrain.PSYCHIC))
        assertNull(fakeOutStop(null, listOf("Flying"), null, null, targetGrounded = false, terrain = Terrain.PSYCHIC))
        assertEquals(FakeOutStop.QUICK_GUARD, fakeOutStop(null, listOf("Dragon"), null, null, quickGuard = true))
        assertEquals(FakeOutStop.NO_FLINCH, fakeOutStop(null, listOf("Dragon"), "innerfocus", null))
        assertEquals(FakeOutStop.NO_FLINCH, fakeOutStop(null, listOf("Bug"), "shielddust", null))
        assertEquals(FakeOutStop.NO_FLINCH, fakeOutStop(null, listOf("Dragon"), null, "covertcloak"))
        // Mold Breaker ignores Inner Focus and Armor Tail, not a Covert Cloak.
        assertNull(fakeOutStop("moldbreaker", listOf("Dragon"), "innerfocus", null))
        assertNull(fakeOutStop("moldbreaker", listOf("Normal"), "armortail", null))
        assertTrue(cannotFlinch(null, "covertcloak", "moldbreaker"))
        assertEquals(setOf("fakeout", "firstimpression"), FIRST_TURN_MOVES)
    }

    @Test fun powderAndSporeMovesMissGrassOvercoatAndGoggles() {
        val powder = move("sleeppowder")
        assertTrue(isPowder(powder) && isPowder(move("ragepowder")) && isPowder(move("spore")))
        assertFalse(isPowder(move("thunderwave")))
        assertEquals(GRASS_POWDER_BLOCK, powderBlock(powder, listOf("Grass"), null, null))
        assertEquals(OVERCOAT, powderBlock(powder, listOf("Psychic"), "overcoat", null))
        assertNull(powderBlock(powder, listOf("Psychic"), "overcoat", null, attackerAbility = "moldbreaker"))
        assertEquals(SAFETY_GOGGLES, powderBlock(powder, listOf("Psychic"), null, "safetygoggles"))
        assertNull(powderBlock(powder, listOf("Psychic"), null, null))
        assertNull(powderBlock(move("thunderwave"), listOf("Grass"), null, null))
    }

    @Test fun redirection() {
        val follow = move("followme")
        val rage = move("ragepowder")
        assertTrue(ignoresRedirection(null, "stalwart") && ignoresRedirection(null, "propellertail"))
        assertTrue(ignoresRedirection(move("snipeshot"), "torrent"))
        assertFalse(ignoresRedirection(move("surf"), "torrent"))
        assertEquals("stalwart", redirectMiss(follow, listOf("Steel", "Dragon"), "stalwart", null))
        assertNull(redirectMiss(follow, listOf("Grass"), "overgrow", null))
        // Rage Powder is a powder move: Grass types, Overcoat and Safety Goggles ignore it; Follow Me pulls them.
        assertEquals(GRASS_POWDER_BLOCK, redirectMiss(rage, listOf("Grass"), "overgrow", null))
        assertEquals(OVERCOAT, redirectMiss(rage, listOf("Psychic"), "overcoat", null))
        assertEquals(SAFETY_GOGGLES, redirectMiss(rage, listOf("Fire"), "blaze", "safetygoggles"))
    }

    @Test fun suckerPunchNeedsAFoeThatAttacks() {
        assertEquals(setOf("suckerpunch", "thunderclap"), NEEDS_FOE_ATTACK)
        assertTrue(suckerPunchSure(attacks = 3, status = 0, setup = false))
        assertTrue(suckerPunchSure(attacks = 2, status = 1, setup = false))
        assertTrue(suckerPunchSure(attacks = 1, status = 0, setup = false)) // attacks alone: it always attacks
        assertFalse(suckerPunchSure(attacks = 1, status = 2, setup = false)) // a support Pokémon
        assertFalse(suckerPunchSure(attacks = 3, status = 1, setup = true)) // a setup Pokémon
    }

    @Test fun wideGuardAndQuickGuard() {
        assertTrue(wideGuardBlocks(move("heatwave")) && wideGuardBlocks(move("earthquake")) && wideGuardBlocks(move("rockslide")))
        assertFalse(wideGuardBlocks(move("flamethrower")))
        assertTrue(quickGuardBlocks(move("fakeout"), 3))
        assertTrue(quickGuardBlocks(move("suckerpunch"), 1))
        // Effective priority: a Prankster Thunder Wave goes first and is stopped; a plain one is not.
        val wave = move("thunderwave")
        assertTrue(quickGuardBlocks(wave, effectivePriority(wave, "prankster", 100.0, Terrain.NONE)))
        assertFalse(quickGuardBlocks(wave, effectivePriority(wave, null, 100.0, Terrain.NONE)))
        assertFalse(quickGuardBlocks(move("followme"), 2)) // aimed at itself
        assertEquals(WIDE_GUARD, sideGuardFor(move("rockslide"), 0, listOf("wideguard", "quickguard")))
        assertEquals(QUICK_GUARD, sideGuardFor(move("fakeout"), 3, listOf("wideguard", "quickguard")))
        assertNull(sideGuardFor(move("fakeout"), 3, listOf("wideguard")))
    }

    @Test fun goodAsGoldBlocksStatusMovesAimedAtIt() {
        listOf("taunt", "encore", "thunderwave", "willowisp", "spore").forEach { assertTrue(it, goodAsGoldBlocks(move(it), "goodasgold")) }
        assertFalse(goodAsGoldBlocks(move("tailwind"), "goodasgold")) // its own side
        assertFalse(goodAsGoldBlocks(move("shadowball"), "goodasgold")) // an attack
        assertFalse(goodAsGoldBlocks(move("taunt"), "goodasgold", attackerAbility = "moldbreaker"))
        assertFalse(goodAsGoldBlocks(move("taunt"), "pressure"))
    }

    @Test fun theSetterWhoseAbilityGoesLastKeepsItsField() {
        data class S(val id: String, val speed: Int, val mega: Boolean = false)
        val fast = S("fast", 150)
        val slow = S("slow", 40)
        assertEquals(slow, fieldSetterOrder(listOf(slow, fast), S::speed, S::mega).last())
        assertEquals(fast, fieldSetterOrder(listOf(slow, fast), S::speed, S::mega, trickRoom = true).last())
        // A Mega's ability goes when it Mega Evolves, after both are out.
        val mega = S("mega", 120, mega = true)
        assertEquals(mega, fieldSetterOrder(listOf(mega, slow), S::speed, S::mega).last())
        assertTrue(fieldWarTie(S("a", 80), S("b", 80), S::speed, S::mega))
        assertFalse(fieldWarTie(S("a", 80), S("b", 80, mega = true), S::speed, S::mega))
        assertTrue(weatherCancelled(listOf("blaze", "cloudnine")) && weatherCancelled(listOf("airlock")))
        assertFalse(weatherCancelled(listOf("drizzle", null)))
    }

    @Test fun choiceLockAndFieldTurns() {
        assertTrue(choiceLocked("choicespecs") && choiceLocked("choiceband") && choiceLocked("choicescarf"))
        assertFalse(choiceLocked("choicescarf", itemGone = true))
        assertFalse(choiceLocked("lifeorb"))
        assertEquals(5, TRICK_ROOM_TURNS)
        assertEquals(4, TAILWIND_TURNS)
        // Trick Room set on turn 3: up on turns 3 to 7, gone on turn 8.
        assertEquals(5, turnsLeft(TRICK_ROOM_TURNS, 3, 3))
        assertEquals(1, turnsLeft(TRICK_ROOM_TURNS, 3, 7))
        assertEquals(0, turnsLeft(TRICK_ROOM_TURNS, 3, 8))
        assertEquals(1, turnsLeft(TAILWIND_TURNS, 1, 4))
        assertEquals(0, turnsLeft(TAILWIND_TURNS, 1, 5))
    }
}
