package app.pokihelp.core.designsystem.components

import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutIdParentData
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Runs the chip layouts for real, with stand-in boxes for text and art, at 1px per dp: a letter is 7px, a symbol 12px and its
 * gap 3px. Chips have no padding here, so "Fire" is 28px, or 43px with its symbol.
 */
class TypeChipLayoutTest {
    private class Scope(override val layoutDirection: LayoutDirection) : MeasureScope {
        override val density = 1f
        override val fontScale = 1f
    }

    /** A measured box; [at] is where its parent put it, null when it was not placed. */
    private abstract class Node(val id: Any?) : Placeable(), Measurable {
        var at: IntOffset? = null
        override val parentData: Any? get() = id?.let { i -> object : LayoutIdParentData { override val layoutId = i } }
        override fun get(alignmentLine: AlignmentLine) = AlignmentLine.Unspecified
        override fun placeAt(position: IntOffset, zIndex: Float, layerBlock: (GraphicsLayerScope.() -> Unit)?) { at = position; placeInside() }
        open fun placeInside() = Unit
        fun sized(w: Int, h: Int) { measuredSize = IntSize(w, h) }
        override fun minIntrinsicWidth(height: Int) = maxIntrinsicWidth(height)
        override fun minIntrinsicHeight(width: Int) = maxIntrinsicHeight(width)
    }

    /** Fixed art or one line of text: as wide as it likes, or cut to its limit. */
    private class Leaf(val w: Int, val h: Int) : Node(null) {
        override fun measure(constraints: Constraints): Placeable = apply { at = null; sized(constraints.constrainWidth(w), constraints.constrainHeight(h)) }
        override fun maxIntrinsicWidth(height: Int) = w
        override fun maxIntrinsicHeight(width: Int) = h
    }

    private class Group(val policy: MeasurePolicy, val children: List<Node>, id: Any?, val scope: Scope) : Node(id) {
        private var place: () -> Unit = {}
        override fun measure(constraints: Constraints): Placeable = apply {
            at = null
            val r = with(policy) { scope.measure(children, constraints) }
            sized(r.width, r.height)
            place = r::placeChildren
        }
        override fun placeInside() = place()
        private fun ask(f: MeasurePolicy.(IntrinsicMeasureScope) -> Int) = policy.f(scope)
        override fun minIntrinsicWidth(height: Int) = ask { with(it) { minIntrinsicWidth(children, height) } }
        override fun maxIntrinsicWidth(height: Int) = ask { with(it) { maxIntrinsicWidth(children, height) } }
        override fun maxIntrinsicHeight(width: Int) = ask { with(it) { maxIntrinsicHeight(children, width) } }
    }

    private var scope = Scope(LayoutDirection.Ltr)
    private fun chip(type: String, id: Any? = CHIP_ID) = Group(SymbolAndNamePolicy(type.length), listOf(Leaf(7 * type.length, 16), Leaf(12, 12)), id, scope)
    private fun marked(type: String) = Group(MarkedChipPolicy, listOf(chip(type), Leaf(16, 16)), CHIP_ID, scope)
    private fun flow(align: Alignment.Horizontal, vararg items: Node) = Group(ChipFlowPolicy(6.dp, 4.dp, align), items.toList(), null, scope)
    private fun Node.lay(max: Int, min: Int = 0): Node = apply { measure(Constraints(minWidth = min, maxWidth = max)); (this as Group).placeInside() }
    private val Node.symbol get() = (this as Group).children[1]
    private val Node.name get() = (this as Group).children[0]

    @Test fun aChipShowsItsSymbolBeforeItsName() {
        val c = chip("Fire").lay(200)
        assertEquals(43, c.measuredWidth)
        assertEquals(16, c.measuredHeight)
        assertEquals(IntOffset(0, 2), c.symbol.at)
        assertEquals(IntOffset(15, 0), c.name.at)
    }

    /** "Electric" needs 56 + 15 = 71px, so in a 70px column no chip shows a symbol, not even "Ice". */
    @Test fun chipsInEqualColumnsAgree() {
        for (t in listOf("Ice", "Fire", "Electric")) {
            assertNull(t, chip(t).lay(70).symbol.at)
            assertEquals(t, IntOffset(0, 2), chip(t).lay(71).symbol.at)
        }
        assertEquals("without its symbol the name starts the chip", IntOffset.Zero, chip("Ice").lay(70).name.at)
    }

    @Test fun aSymbolTallerThanItsChipIsLeftOut() {
        val c = chip("Fire").also { it.measure(Constraints(maxWidth = 200, maxHeight = 11)); it.placeInside() }
        assertNull(c.symbol.at)
    }

    @Test fun leastWidthIsTheNameAndFullWidthAddsTheSymbol() {
        assertEquals(28, chip("Fire").minIntrinsicWidth(0))
        assertEquals(43, chip("Fire").maxIntrinsicWidth(0))
        assertEquals(28 + 4 + 16, marked("Fire").minIntrinsicWidth(0))
        assertEquals(43 + 4 + 16, marked("Fire").maxIntrinsicWidth(0))
    }

    @Test fun aFlowShowsEverySymbolOrNone() {
        val wide = flow(Alignment.Start, chip("Fire"), chip("Ice")).lay(43 + 6 + 36) as Group
        assertTrue(wide.children.all { it.symbol.at != null })
        assertEquals(16, wide.measuredHeight)
        assertEquals(IntOffset(49, 0), wide.children[1].at)
        val tight = flow(Alignment.Start, chip("Fire"), chip("Ice")).lay(43 + 6 + 35) as Group
        assertTrue(tight.children.all { it.symbol.at == null })
        assertEquals("no line added", 16, tight.measuredHeight)
        assertEquals(listOf(28, 21), tight.children.map { it.measuredWidth })
    }

    /** The shield after an immune type keeps its 16px when the flow drops the symbols: it used to be squeezed by its chip's. */
    @Test fun aMarkAfterAChipIsNeverSqueezed() {
        for (max in 48..200) {
            val f = flow(Alignment.Start, marked("Fire"), marked("Ice")).lay(max) as Group
            val shown = f.children.map { m -> ((m as Group).children[0]).symbol.at != null }
            assertEquals("all or none at $max", 1, shown.distinct().size)
            f.children.forEach { m ->
                val (chip, mark) = (m as Group).children
                assertEquals("mark at $max", 16, mark.measuredWidth)
                assertEquals("mark follows its chip at $max", chip.measuredWidth + 4, mark.at!!.x)
                assertEquals(m.measuredWidth, mark.at!!.x + 16)
            }
        }
    }

    @Test fun textBesideChipsWrapsWithinTheFlow() {
        val f = flow(Alignment.Start, Leaf(300, 20), chip("Fire")).lay(100) as Group
        assertEquals(100, f.children[0].measuredWidth)
        assertEquals(IntOffset(0, 24), f.children[1].at)
    }

    @Test fun endAlignedLinesMirrorInRightToLeft() {
        fun xs(dir: LayoutDirection, align: Alignment.Horizontal): List<Int> {
            scope = Scope(dir)
            return (flow(align, chip("Fire"), chip("Ice")).lay(200, min = 200) as Group).children.map { it.at!!.x }
        }
        // 43 + 6 + 36 = 85px of chips in 200px.
        assertEquals(listOf(0, 49), xs(LayoutDirection.Ltr, Alignment.Start))
        assertEquals(listOf(115, 164), xs(LayoutDirection.Ltr, Alignment.End))
        assertEquals("starts at the right", listOf(157, 115), xs(LayoutDirection.Rtl, Alignment.Start))
        assertEquals("ends at the left", listOf(42, 0), xs(LayoutDirection.Rtl, Alignment.End))
    }
}
