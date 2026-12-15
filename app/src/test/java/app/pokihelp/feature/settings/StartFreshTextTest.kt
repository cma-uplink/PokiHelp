package app.pokihelp.feature.settings

import app.pokihelp.core.data.SettingsDamage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StartFreshTextTest {
    @Test fun saysExactlyWhatGoes() {
        assertNull(settingsFreshRemoves(SettingsDamage.NONE))
        assertEquals("your saved calcs", settingsFreshRemoves(SettingsDamage.SAVED_CALCS))
        assertEquals(
            "your saved calcs, favorites, settings, Showdown name, recent calcs, recent Pokémon and recent searches",
            settingsFreshRemoves(SettingsDamage.WHOLE_FILE),
        )
    }
}
