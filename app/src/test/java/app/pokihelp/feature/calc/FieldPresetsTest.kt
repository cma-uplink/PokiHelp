package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.feature.tracker.FieldKey
import app.pokihelp.feature.tracker.fieldIcon
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    /** Every condition the calc offers (presets, weather, terrain, ally and field abilities) has its own glyph; so do the tracker's toggles. */
    @Test fun everyConditionHasAGlyph() {
        assertEquals(FieldPreset.entries.size, FieldPreset.entries.map { it.icon }.distinct().size)
        Weather.entries.drop(1).forEach { assertNotNull("$it", FieldIcons.of(it)) }
        Terrain.entries.drop(1).forEach { assertNotNull("$it", FieldIcons.of(it)) }
        val abilities = ALLY_ABILITIES + FIELD_WIDE_ABILITIES
        abilities.forEach { (id, name) -> assertNotNull(name, FieldIcons.ability(id)) }
        assertEquals(abilities.size, abilities.mapNotNull { FieldIcons.ability(it.first) }.distinct().size)
        assertNotNull(FieldIcons.ability("friendguard"))
        FieldKey.entries.filter { it != FieldKey.WEATHER && it != FieldKey.TERRAIN }.forEach { assertNotNull("$it", fieldIcon(it, "on")) }
    }

    @Test fun closedFieldShowsWeatherTailwindTrickRoomAndScreens() {
        assertEquals(listOf(FieldPreset.SUN, FieldPreset.RAIN, FieldPreset.SAND, FieldPreset.SNOW, FieldPreset.TAILWIND, FieldPreset.TRICK_ROOM, FieldPreset.SCREENS), COLLAPSED_PRESETS)
    }
}
