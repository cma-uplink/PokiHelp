package app.pokihelp.feature.teams.page

import androidx.compose.runtime.saveable.SaverScope
import app.pokihelp.boards.SlotFixtures
import org.junit.Assert.assertEquals
import org.junit.Test

/** The open "Move this item?" question survives a rotation ([itemMoveSaver]). */
class ItemMoveSaverTest {
    private val scope = SaverScope { true }

    @Test fun theQuestionComesBackWithItsBuild() {
        for (m in listOf(ItemMove("lifeorb", 3, 4), ItemMove("lifeorb", 3, 4, SlotFixtures.garchomp))) {
            val kept = with(itemMoveSaver) { scope.save(m) }!!
            assertEquals(m, itemMoveSaver.restore(kept))
        }
    }

    @Test fun noQuestionKeepsNothing() = assertEquals(null, with(itemMoveSaver) { scope.save(null) })
}
