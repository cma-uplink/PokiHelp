package app.pokihelp.feature.prep

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Vs the meta ruler opened big: the same shared sheet as the Speed line. */
class VsMetaLineSheetTest {
    @Test fun theSetIsOneLine() {
        val slot = TeamSlot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, Stats(0, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        assertEquals("Jolly · Choice Scarf · Rough Skin", vsMetaSetWords(RealData.data, slot))
        assertEquals("Jolly", vsMetaSetWords(RealData.data, slot.copy(item = null, ability = null)))
    }

    @Test fun eachSpriteIsReadWithItsNameAndDamage() = assertEquals("Garchomp, up to 88%", vsMetaMarkSpoken("Garchomp", 87.5))

    private val screen = File("src/main/java/app/pokihelp/feature/prep/MassCalcScreen.kt").readText()
    private val sheet = File("src/main/java/app/pokihelp/feature/prep/VsMetaLineSheet.kt").readText()

    @Test fun theRulerOpensTheSharedSheet() {
        assertTrue("onExpand = { rulerOpen = true }" in screen)
        assertTrue("VsMetaLineSheet(" in screen)
        assertTrue("ExpandedLineSheet(" in sheet)
        assertTrue("zoneFrom = 100.0" in sheet) // the KO zone, as on the card
        assertTrue("focusValue = 100.0" in sheet) // it opens on the KO mark
        assertFalse("IntrinsicSize.Min" in sheet)
        assertFalse("fillMaxHeight" in sheet)
        assertFalse("win %" in sheet.lowercase())
    }
}
