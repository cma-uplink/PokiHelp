package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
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
}
