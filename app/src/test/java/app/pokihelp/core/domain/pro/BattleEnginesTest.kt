package app.pokihelp.core.domain.pro

import app.pokihelp.RealData
import app.pokihelp.core.domain.pro.live.DefaultBattleEngine
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleEnginesTest {
    @Test fun theFactoryMakesTheRealEngine() {
        assertTrue(BattleEngines.create(RealData.data, null) is DefaultBattleEngine)
    }
}
