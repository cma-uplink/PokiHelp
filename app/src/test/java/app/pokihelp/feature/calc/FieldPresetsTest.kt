package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldPresetsTest {
    private val base = defaultInputs(RealData.data)

    @Test fun weatherPresetsReplaceEachOtherAndToggleOff() {
        val sun = togglePreset(base, FieldPreset.SUN)
        assertEquals(Weather.SUN, sun.field.weather)
        assertTrue(presetOn(sun, FieldPreset.SUN))
        val rain = togglePreset(sun, FieldPreset.RAIN)
        assertEquals(Weather.RAIN, rain.field.weather)
        assertFalse(presetOn(rain, FieldPreset.SUN))
        assertEquals(Weather.NONE, togglePreset(rain, FieldPreset.RAIN).field.weather)
    }

    @Test fun terrainScreensTailwindAndTrickRoom() {
        val psychic = togglePreset(togglePreset(base, FieldPreset.SUN), FieldPreset.PSYCHIC)
        assertEquals(Terrain.PSYCHIC, psychic.field.terrain)
        assertEquals(Weather.SUN, psychic.field.weather) // a terrain leaves the weather alone
        val screens = togglePreset(base, FieldPreset.SCREENS)
        assertTrue(screens.field.reflect && screens.field.lightScreen)
        assertFalse(togglePreset(screens, FieldPreset.SCREENS).field.reflect)
        assertFalse(presetOn(base.copy(field = base.field.copy(reflect = true)), FieldPreset.SCREENS)) // both screens, not one
        assertTrue(togglePreset(base, FieldPreset.TAILWIND).tailwind)
        assertTrue(togglePreset(base, FieldPreset.TRICK_ROOM).trickRoom)
        assertFalse(togglePreset(togglePreset(base, FieldPreset.TRICK_ROOM), FieldPreset.TRICK_ROOM).trickRoom)
    }

    @Test fun clearAllKeepsTheFormat() {
        val busy = base.copy(field = Field(doubles = false, weather = Weather.SUN, crit = true), tailwind = true, trickRoom = true)
        assertEquals(base.copy(field = Field(doubles = false)), clearField(busy))
    }
}
