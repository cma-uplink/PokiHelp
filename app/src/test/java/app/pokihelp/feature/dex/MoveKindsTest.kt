package app.pokihelp.feature.dex

import app.pokihelp.core.data.Move
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveKindsTest {
    private fun mv(id: String, flags: List<String> = emptyList(), priority: Int = 0, target: String = "normal") =
        Move(id, id, "Normal", "Physical", 50, 100, 10, priority, target, "", flags = flags)

    @Test fun `sound flag matches SOUND only among flag kinds`() {
        val m = mv("hypervoice", listOf("sound"))
        assertEquals(listOf(MoveKind.SOUND), MoveKind.entries.filter { it.matches(m) })
    }

    @Test fun `priority above zero matches PRIORITY`() {
        assertTrue(MoveKind.PRIORITY.matches(mv("quick", priority = 1)))
        assertFalse(MoveKind.PRIORITY.matches(mv("slow", priority = -6)))
        assertFalse(MoveKind.PRIORITY.matches(mv("plain")))
    }

    @Test fun `spread targets`() {
        val eq = mv("earthquake", target = "allAdjacent")
        assertTrue(MoveKind.HITS_EVERYONE.matches(eq))
        assertFalse(MoveKind.HITS_BOTH_FOES.matches(eq))
        assertTrue(MoveKind.HITS_BOTH_FOES.matches(mv("rockslide", target = "allAdjacentFoes")))
    }

    @Test fun `spread is both kinds of spread move`() {
        assertEquals(listOf(true, true, false), listOf("allAdjacent", "allAdjacentFoes", "normal").map { MoveKind.SPREAD.matches(mv("x", target = it)) })
    }

    /** The three kinds told by move id: every id they name is a move of the game data. */
    @Test fun `pivoting, redirection and speed control`() {
        val moves = app.pokihelp.RealData.data.moves
        fun ids(k: MoveKind) = moves.filter(k::matches).map { it.id }
        assertTrue(ids(MoveKind.PIVOTING).containsAll(listOf("uturn", "voltswitch", "partingshot", "batonpass")))
        assertTrue(ids(MoveKind.REDIRECTION).containsAll(listOf("followme", "ragepowder")))
        assertTrue(ids(MoveKind.SPEED_CONTROL).containsAll(listOf("tailwind", "trickroom", "icywind", "electroweb", "thunderwave")))
        assertFalse("protect" in ids(MoveKind.SPEED_CONTROL)); assertFalse("earthquake" in ids(MoveKind.PIVOTING))
    }

    /** One target in the data, but both foes on Psychic Terrain, as the calc has it. */
    @Test fun `expanding force is a spread move`() {
        val data = app.pokihelp.RealData.data
        assertTrue(TERRAIN_SPREAD_MOVES.all { MoveKind.SPREAD.matches(data.movesById.getValue(it)) })
        assertTrue(data.moves.filter(MoveKind.SPEED_CONTROL::matches).map { it.id }.containsAll(listOf("zapcannon", "quash", "afteryou", "speedswap")))
    }

    @Test fun `the sheet shows every kind, singles without the spread ones`() {
        assertEquals(MoveKind.entries.toList(), kindOptions(moves, emptySet(), doubles = true).map { it.first })
        assertEquals(0, kindOptions(moves, emptySet(), doubles = true).first { it.first == MoveKind.PUNCH }.second)
        val singles = kindOptions(moves, setOf(MoveKind.SPREAD), doubles = false).map { it.first }
        assertTrue(MoveKind.SPREAD in singles); assertFalse(MoveKind.REDIRECTION in singles)
    }

    @Test fun `heal and charge flags map to Healing and Two-turn`() {
        assertTrue(MoveKind.HEALING.matches(mv("roost", listOf("heal"))))
        assertTrue(MoveKind.TWO_TURN.matches(mv("solarbeam", listOf("charge"))))
    }

    private val moves = listOf(
        mv("a", listOf("sound")), mv("b", listOf("sound", "pulse")), mv("c", listOf("pulse")),
        mv("d", listOf("noparentalbond")), mv("e", target = "allAdjacent"), mv("f", target = "allAdjacentFoes"),
    )

    @Test fun `chips count per kind and omit zero`() {
        val chips = kindChips(moves, emptySet(), doubles = true)
        assertEquals(listOf(MoveKind.SPREAD to 2, MoveKind.SOUND to 2, MoveKind.PULSE to 2, MoveKind.HITS_BOTH_FOES to 1, MoveKind.HITS_EVERYONE to 1), chips)
    }

    @Test fun `singles omits both spread kinds`() {
        assertEquals(listOf(MoveKind.SOUND, MoveKind.PULSE), kindChips(moves, emptySet(), doubles = false).map { it.first })
    }

    @Test fun `selectedKindWithZeroCountStillShown`() {
        val chips = kindChips(moves, setOf(MoveKind.PUNCH), doubles = true)
        assertTrue(MoveKind.PUNCH to 0 in chips)
    }

    @Test fun `noparentalbond never produces a chip`() {
        val chips = kindChips(listOf(mv("d", listOf("noparentalbond"))), emptySet(), doubles = true)
        assertTrue(chips.isEmpty())
    }

    @Test fun `filterMoves keeps moves with any selected kind`() {
        assertEquals(listOf("a", "b", "c"), filterMoves(moves, null, emptySet(), setOf(MoveKind.SOUND, MoveKind.PULSE)).map { it.id })
        assertEquals(moves.size, filterMoves(moves, null, emptySet()).size)
    }
}
