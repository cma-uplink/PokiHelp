package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import app.pokihelp.TestData
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The stand-ins for forms with no sprite file (bug B2): gen5 canvas, ink-outlined, framed for small slots, one per form. */
class OwnSpritesTest {
    private val ink = VoxelIcons.INK.toArgb()

    @Test fun everyListedFormIsAChampionsSpriteIdWithItsTypes() {
        val species = Json.parseToJsonElement(File("src/main/assets/champions.json").readText()).jsonObject.getValue("species").jsonArray
        val byId = species.associate { e ->
            val s = e.jsonObject
            s.getValue("spriteId").jsonPrimitive.content to s.getValue("types").jsonArray.map { it.jsonPrimitive.content }
        }
        for (id in listOf("scrafty-mega", "falinks-mega", "barbaracle-mega", "scolipede-mega")) assertNotNull(id, OwnSprites.forId(id))
        OwnSprites.TYPES.forEach { (id, types) -> assertEquals(id, byId[id], types) }
        assertNull(OwnSprites.forId("garchomp-mega")) // has a gen5 file
    }

    @Test fun artIsOnTheGen5CanvasOutlinedAndFramed() {
        val drawn = OwnSprites.TYPES.keys.associateWith { OwnSprites.forId(it)!!.pixels() }
        drawn.forEach { (id, px) ->
            assertEquals("$id canvas", 96, px.size)
            assertEquals("$id width", 96, px[0].size)
            // Shadow pixels (translucent) and the sparkles in the air sit outside the outline; the rest is ink-ringed.
            val air = setOf(OwnSprites.GLINT.toArgb(), androidx.compose.ui.graphics.Color.White.toArgb())
            val opaque = Array(96) { y -> IntArray(96) { x -> px[y][x].takeIf { it ushr 24 == 0xFF && it !in air } ?: 0 } }
            assertEquals("$id: fill outside the ink ring", emptyList<Pair<Int, Int>>(), opaque.unoutlined(ink))
            val b = opaque.bounds()!!
            assertTrue("$id frame ${b.toList()}", b[0] >= 16 && b[1] >= 10 && b[2] <= 80 && b[3] <= 82)
            assertTrue("$id is too small", opaque.opaqueCount() > 1400)
        }
        assertTrue("Raichu X and Y look the same", !drawn.getValue("raichu-megax").sameAs(drawn.getValue("raichu-megay")))
    }

    @Test fun previewSheet() {
        val cells = OwnSprites.TYPES.keys.map { it to OwnSprites.forId(it)!!.pixels().scaled(2) }
        ArtPreview.sheet("own-sprites.png", cells, 0xFFECE7DD.toInt(), columns = 4)
        ArtPreview.sheet("own-sprites-dark.png", cells, 0xFF424456.toInt(), columns = 4)
    }

    @Test fun aMissingMegaDrawsItsBaseFormWithALetteredBadge() {
        assertEquals("scrafty", OwnSprites.baseOf("scrafty-mega"))
        assertEquals("raichu", OwnSprites.baseOf("raichu-megax"))
        assertEquals("raichu", OwnSprites.baseOf("raichu-megay"))
        assertEquals("magearna-original", OwnSprites.baseOf("magearna-originalmega"))
        assertNull(OwnSprites.baseOf("garchomp-mega"))
        OwnSprites.TYPES.keys.forEach { id -> val b = OwnSprites.baseOf(id)!!; assertTrue("$id -> $b", b.isNotBlank() && !b.contains("mega")) }
        assertEquals("X", OwnSprites.mark("raichu-megax"))
        assertEquals("Y", OwnSprites.mark("raichu-megay"))
        assertNull(OwnSprites.mark("scrafty-mega"))
        assertNull(OwnSprites.mark("magearna-originalmega"))
    }

    @Test fun badgesAreInkRingedAndDistinct() {
        val drawn = listOf(null, "X", "Y").map { OwnSprites.badge(it).pixels() }
        drawn.forEach { px ->
            assertEquals(OwnSprites.BADGE, px.size)
            assertEquals(emptyList<Pair<Int, Int>>(), px.unoutlined(ink))
            assertTrue(px.opaqueCount() > 150)
        }
        for (i in drawn.indices) for (j in i + 1 until drawn.size) assertTrue("badges $i and $j are the same", !drawn[i].sameAs(drawn[j]))
    }

    /** The slot as SpriteSlot lays it out at 2x: the base sprite (a placeholder box: no sprite files in test resources) and the badge. */
    @Test fun standInPreview() {
        fun slot(mark: String?): Pixels {
            val out = Array(192) { y -> IntArray(192) { x ->
                val edge = x in 32..159 && y in 40..167 && (x == 32 || x == 159 || y == 40 || y == 167)
                if (edge) 0xFF6E6A80.toInt() else if (x in 32..159 && y in 40..167) 0xFFB9B4C8.toInt() else 0
            } }
            val badge = OwnSprites.badge(mark).pixels().scaled(3) // 0.3 x 96dp at 2x = 57px: 3x of the 16 grid
            val ox = 192 - 8 - badge[0].size; val oy = 192 - 8 - badge.size
            badge.forEachIndexed { y, row -> row.forEachIndexed { x, c -> if (c != 0) out[oy + y][ox + x] = c } }
            return out
        }
        val cells = listOf("scrafty-mega" to slot(null), "raichu-megax" to slot("X"), "raichu-megay" to slot("Y")) +
            listOf(null, "X", "Y").map { "badge ${it ?: "plain"} 6x" to OwnSprites.badge(it).pixels().scaled(6) }
        ArtPreview.sheet("mega-stand-in.png", cells, 0xFFECE7DD.toInt(), columns = 3)
        ArtPreview.sheet("mega-stand-in-dark.png", cells, 0xFF424456.toInt(), columns = 3)
    }

    /** "Not in Champions yet" comes from the data's status alone: a release, or a new upcoming form, needs no app change. */
    @Test fun theNotInChampionsMarkFollowsTheDataNotAList() {
        assertTrue(TestData.darkraiMega.isUpcoming)
        assertTrue(!TestData.darkraiMega.copy(status = "legal").isUpcoming)
        assertTrue(TestData.garchompMega.copy(id = "newmega", spriteId = "new-mega", status = "upcoming").isUpcoming)
        val ui = File("src/main/java").walk().filter { it.extension == "kt" && it.readText().let { t -> ("NotInChampionsNote(" in t || "Not in Champions yet" in t) && "isUpcoming" in t } }.map { it.name }.toSet()
        assertTrue("$ui", ui.containsAll(listOf("DetailHeader.kt", "SearchScreen.kt", "CalcPickers.kt", "SpriteViewer.kt")))
    }
}
