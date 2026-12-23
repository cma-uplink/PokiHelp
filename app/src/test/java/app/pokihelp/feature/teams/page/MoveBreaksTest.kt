package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Test

class MoveBreaksTest {
    private val data = RealData.data
    private val ids = pageInput().rosterIds
    private fun placed(moves: List<String?>): MoveBreaks {
        val team = handTeamWith(1) { it.copy(moves = moves) }
        return placeMoveBreaks(data, team[1], breaksIn(data, ids, team, 1, SheetField.MOVES))
    }

    @Test fun breaksSitUnderTheirMove() {
        assertEquals(MoveBreaks(mapOf(2 to listOf("Incineroar can't learn Knock Off.")), emptyList()), placed(listOf("fakeout", "flareblitz", "knockoff", "partingshot")))
        assertEquals(MoveBreaks(mapOf(1 to listOf("Incineroar has Fake Out twice.")), emptyList()), placed(listOf("fakeout", "fakeout", "flareblitz", "partingshot")))
        assertEquals(setOf(0), placed(listOf("notamove", "fakeout", "flareblitz", "partingshot")).byMove.keys)
        assertEquals(MoveBreaks(emptyMap(), listOf("Something else.")), placeMoveBreaks(data, handTeam[1], listOf("Something else.")))
    }
}
