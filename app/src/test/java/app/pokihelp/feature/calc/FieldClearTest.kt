package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.tracker.FieldKey
import app.pokihelp.feature.tracker.fieldIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class FieldClearTest {
    private val base = defaultInputs(RealData.data)

    @Test fun clearAllKeepsTheFormat() {
        val busy = base.copy(field = Field(doubles = false, weather = Weather.SUN, crit = true), tailwind = true, trickRoom = true)
        assertEquals(base.copy(field = Field(doubles = false)), clearField(busy))
    }

    /** Every condition the calc offers (weather, terrain, ally and field abilities) has its own glyph; so do the tracker's toggles. */
    @Test fun everyConditionHasAGlyph() {
        Weather.entries.drop(1).forEach { assertNotNull("$it", FieldIcons.of(it)) }
        Terrain.entries.drop(1).forEach { assertNotNull("$it", FieldIcons.of(it)) }
        val abilities = ALLY_ABILITIES + FIELD_WIDE_ABILITIES
        abilities.forEach { (id, name) -> assertNotNull(name, FieldIcons.ability(id)) }
        assertEquals(abilities.size, abilities.mapNotNull { FieldIcons.ability(it.first) }.distinct().size)
        assertNotNull(FieldIcons.ability("friendguard"))
        FieldKey.entries.filter { it != FieldKey.WEATHER && it != FieldKey.TERRAIN }.forEach { assertNotNull("$it", fieldIcon(it, "on")) }
    }

    @Test fun theClosedFieldNamesWhatIsOnWithoutTheFormat() {
        assertEquals("", fieldOnSummary(base))
        assertEquals("Rain · Trick Room", fieldOnSummary(base.copy(field = base.field.copy(weather = Weather.RAIN), trickRoom = true)))
    }
}
