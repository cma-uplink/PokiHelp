package app.pokihelp.feature.dex

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpriteViewerTest {
    private val data = RealData.data
    private fun forms(id: String) = viewerForms(data, data.speciesById.getValue(id)).map { it.id }
    private fun labels(id: String) = viewerForms(data, data.speciesById.getValue(id)).map(::viewerFormLabel)

    @Test fun `base first then Megas then the other forms`() {
        assertEquals(listOf("slowbro", "slowbromega", "slowbrogalar"), forms("slowbro"))
        assertEquals(listOf("Base", "Mega X", "Mega Y"), labels("charizard"))
        assertEquals(listOf("Base", "Blade"), labels("aegislash")) // battle-only forms, which the page's switcher leaves out
    }

    @Test fun `any form lists the same family`() {
        assertEquals(forms("slowbro"), forms("slowbromega"))
        assertEquals(forms("slowbro"), forms("slowbrogalar"))
        assertEquals(listOf("darkraimega"), forms("darkraimega")) // the base isn't in the data
    }

    /** Every form can be reached and told apart: its shape has a label of its own, and male and female have their own control. */
    @Test fun `every species is in its own family with distinct controls`() = data.species.forEach { s ->
        val family = viewerForms(data, s)
        assertTrue(s.id, s in family)
        assertEquals(s.id, family.size, family.map { viewerFormLabel(it) to isFemale(it) }.toSet().size)
        val shapes = viewerShapes(family, s)
        assertTrue(s.id, s in shapes)
        assertEquals(s.id, shapes.size, shapes.map(::viewerFormLabel).toSet().size)
        assertEquals(s.id, family.toSet(), family.flatMap { f -> viewerShapes(family, f) }.toSet())
    }

    private fun sexes(id: String) = data.speciesById.getValue(id).let { viewerSexes(viewerForms(data, it), it) }?.let { (m, f) -> m.id to f.id }

    @Test fun `male and female only where the data has both`() {
        assertEquals("indeedee" to "indeedeef", sexes("indeedee")); assertEquals("indeedee" to "indeedeef", sexes("indeedeef"))
        assertNull(sexes("garchomp"))
        // The Megas of a pair keep the control, and a change of shape keeps the sex.
        assertEquals("meowsticmmega" to "meowsticfmega", sexes("meowsticmmega"))
        val female = data.speciesById.getValue("meowsticf")
        assertEquals(listOf("meowsticf", "meowsticfmega"), viewerShapes(viewerForms(data, female), female).map { it.id })
    }

    @Test fun `zoom stays between 1 and 4 and the picture never leaves its frame`() {
        val far = PictureZoom().by(9f, 5000f, -5000f, side = 300f)
        assertEquals(PictureZoom(4f, 450f, -450f), far)
        assertEquals(PictureZoom(), far.by(0.01f, 40f, 40f, side = 300f))
        assertEquals(PictureZoom(), PictureZoom().by(1f, 40f, 40f, side = 300f)) // at 1× there is nothing to move
        assertEquals(PictureZoom(2f), PictureZoom().toggled()); assertEquals(PictureZoom(), far.toggled())
    }

    @Test fun `only a clear swipe down closes`() {
        assertTrue(closesViewer(10f, 100f, far = 80f))
        assertFalse(closesViewer(0f, 60f, far = 80f)); assertFalse(closesViewer(0f, -200f, far = 80f)); assertFalse(closesViewer(90f, 100f, far = 80f))
    }
}
