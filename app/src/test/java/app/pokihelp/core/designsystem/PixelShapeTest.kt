package app.pokihelp.core.designsystem

import androidx.compose.animation.core.Easing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelShapeTest {
    // density 2: c2 step = 4px, c4 = 2 steps of 4px, c8 = 2 steps of 8px.
    private val d = 2f

    @Test fun c2HasTwelveVerticesWithOneStairPerCorner() {
        val p = PixelShapes.c2.points(100f, 60f, d)
        assertEquals(12, p.size)
        assertEquals(listOf(Offset(0f, 4f), Offset(4f, 4f), Offset(4f, 0f)), p.take(3))
        assertEquals(listOf(Offset(96f, 0f), Offset(96f, 4f), Offset(100f, 4f)), p.subList(3, 6))
    }

    @Test fun c4HasTwentyVerticesAndTwoStairs() {
        val p = PixelShapes.c4.points(100f, 60f, d)
        assertEquals(20, p.size)
        assertEquals(
            listOf(Offset(0f, 8f), Offset(4f, 8f), Offset(4f, 4f), Offset(8f, 4f), Offset(8f, 0f)),
            p.take(5),
        )
    }

    @Test fun c8BottomHasSquareTopAndSteppedBottom() {
        val p = PixelShapes.c8Bottom.points(100f, 60f, d)
        assertEquals(2 + 10, p.size)
        assertEquals(Offset(0f, 0f), p[0])
        assertEquals(Offset(100f, 0f), p[1])
        assertEquals(Offset(100f, 44f), p[2])   // right edge down to the first bottom-right stair
        assertEquals(Offset(84f, 60f), p[6])    // last stair lands on the bottom edge
        assertTrue(p.none { it.y < 0f || it.x < 0f || it.x > 100f || it.y > 60f })
    }

    @Test fun stepSnapsToWholePhysicalPixels() {
        // 2dp at 2.625 = 5.25 -> 5px
        val p = PixelShapes.c2.points(100f, 60f, 2.625f)
        assertEquals(Offset(5f, 5f), p[1])
        assertEquals(1f, PixelCornerShape(0.1.dp, 1).points(10f, 10f, 1f)[1].x, 0f)
    }


    @Test fun stepEasingReturnsOnlyNDiscreteValues() {
        val e: Easing = PokiMotion.stepEasing(4)
        val vals = (1..1000).map { e.transform(it / 1000f) }.toSet()
        assertEquals(setOf(0.25f, 0.5f, 0.75f, 1f), vals)
        assertEquals(0f, e.transform(0f), 0f)
    }

    @Test fun insetRingKeepsOuterStairCount() {
        // 12x12 at 1x with 4px steps: outer fits 1 stair; the inset ring must keep it (not shrink to 0 stairs).
        val shape = PixelCornerShape(4.dp, 2)
        assertEquals(shape.points(12f, 12f, 1f).size, shape.points(12f, 12f, 1f, inset = 2f).size)
    }

    @Test fun snapPxIsWholeAndAtLeastOne() {
        assertEquals(5f, 2.dp.snapPx(2.625f), 0f)
        assertEquals(11f, 4.dp.snapPx(2.625f), 0f)
        assertEquals(1f, 0.1.dp.snapPx(1f), 0f)
        assertEquals(0f, 0.dp.snapPx(3f), 0f)
    }
}
