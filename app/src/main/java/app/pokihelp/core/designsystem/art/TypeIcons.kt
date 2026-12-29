package app.pokihelp.core.designsystem.art

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.components.TypeNameTip
import app.pokihelp.core.designsystem.components.longPressReveal
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.domain.ALL_TYPES
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A filled shape in face-box units: 0..100 right and down, whatever the pixel grid. */
internal typealias Shape = (Double, Double) -> Boolean

/**
 * Bitto's own symbols for the 18 types, in the [StatusArt] style: lit from the top left, extruded down and right, ringed in
 * ink. Each stands for what its type means (a paw for Normal, an anvil for Steel) and has its own silhouette, so it reads
 * without colour. Shapes are geometry, painted afresh on the 16, 24 and 32 grids. Never tint them, and always show or speak
 * the type's name too.
 */
object TypeIcons {
    private fun ramp(h: Long, m: Long, l: Long) = VoxelIcons.Ramp(Color(h), Color(m), Color(l))
    private val FOAM = ramp(0xFFFFFFFF, 0xFFDDEBFF, 0xFF8FA9D0)
    private val SKY = ramp(0xFFCDEBFF, 0xFF7CC4FF, 0xFF2F74C8)
    private val LEAF = ramp(0xFFD2F7A6, 0xFF8FE05A, 0xFF3E9A34)
    private val FROST = ramp(0xFFFFFFFF, 0xFFD3F5FF, 0xFF6FB9D8)
    private val VENOM = ramp(0xFFF3C6FF, 0xFFD277F2, 0xFF9A3FC0)
    private val SAND = ramp(0xFFFFE9BE, 0xFFF0BE74, 0xFFB57B38)
    private val ORB = ramp(0xFFF0D6FF, 0xFFC79BFF, 0xFF8250CC)
    private val LIME = ramp(0xFFF6FFB0, 0xFFD8EC58, 0xFF8FA422)
    private val STONE = ramp(0xFFEDE4CC, 0xFFBDAF8E, 0xFF7E7258)
    private val SHEET = ramp(0xFFFFFFFF, 0xFFE4D8F8, 0xFFA48FCB)
    private val SCALE = ramp(0xFFD6DAFF, 0xFF9BA6FF, 0xFF5A66D6)
    private val DUSK = ramp(0xFFE4DAEC, 0xFFB9AAC8, 0xFF7C6C8E)

    // ---- Geometry, in face-box units ----

    internal fun points(v: DoubleArray) = List(v.size / 2) { v[2 * it] to v[2 * it + 1] }
    internal fun within(pts: List<Pair<Double, Double>>): Shape = { x, y -> PixelIconsHd.inPolygon(pts, x, y) }
    internal fun poly(vararg v: Double): Shape = within(points(v))

    /** A closed smooth curve through the points (Catmull-Rom); a point given twice is a sharp corner. */
    internal fun curve(vararg v: Double): Shape {
        val p = points(v)
        fun c(a: Double, b: Double, c: Double, d: Double, t: Double) =
            b + t / 2 * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)))
        return within(p.indices.flatMap { i ->
            val (a, b, e, f) = List(4) { p[(i + it) % p.size] }
            List(8) { s -> c(a.first, b.first, e.first, f.first, s / 8.0) to c(a.second, b.second, e.second, f.second, s / 8.0) }
        })
    }

    /** An ellipse, turned [deg] clockwise. */
    internal fun oval(cx: Double, cy: Double, rx: Double, ry: Double, deg: Double = 0.0): Shape {
        val c = cos(deg * PI / 180); val s = sin(deg * PI / 180)
        return { x, y -> hypot(((x - cx) * c + (y - cy) * s) / rx, ((y - cy) * c - (x - cx) * s) / ry) <= 1 }
    }

    internal fun line(w: Double, ax: Double, ay: Double, bx: Double, by: Double): Shape =
        { x, y -> StatusArt.segDist(x, y, ax, ay, bx, by) <= w / 2 }

    /** A star of [n] points round ([cx], [cy]), point up. */
    internal fun star(n: Int, cx: Double, cy: Double, outer: Double, inner: Double): Shape =
        within(List(2 * n) { i -> (if (i % 2 == 0) outer else inner).let { r -> cx + r * sin(i * PI / n) to cy - r * cos(i * PI / n) } })

    internal fun any(vararg s: Shape): Shape = { x, y -> s.any { it(x, y) } }

    /** [s] and its mirror image about the vertical centre line. */
    internal fun both(s: Shape): Shape = { x, y -> s(x, y) || s(100 - x, y) }

    // ---- The symbols ----

    /** One shape and its colours, back to front; [marks] are painted on its face, the first that covers a pixel wins. */
    private class Part(val shape: Shape, val ramp: VoxelIcons.Ramp, vararg val marks: Pair<Shape, Color>)

    private val symbols: Map<String, List<Part>> by lazy {
        mapOf(
            // An everyday animal's paw print.
            "normal" to listOf(
                Part(any(
                    curve(50.0, 52.0, 68.0, 62.0, 80.0, 82.0, 70.0, 99.0, 50.0, 93.0, 30.0, 99.0, 20.0, 82.0, 32.0, 62.0),
                    both(any(oval(11.0, 46.0, 11.0, 15.0, -20.0), oval(33.0, 16.0, 11.0, 16.0))),
                ), VoxelIcons.CREAM),
            ),
            // A fire with three tongues.
            "fire" to listOf(
                Part(
                    curve(
                        50.0, 100.0, 20.0, 95.0, 5.0, 72.0, 8.0, 48.0, 12.0, 26.0, 12.0, 26.0, 30.0, 46.0, 38.0, 26.0, 54.0, 0.0, 54.0, 0.0,
                        62.0, 26.0, 72.0, 44.0, 88.0, 22.0, 88.0, 22.0, 94.0, 48.0, 95.0, 72.0, 80.0, 95.0,
                    ),
                    VoxelIcons.ORANGE, curve(50.0, 96.0, 30.0, 88.0, 30.0, 70.0, 52.0, 44.0, 52.0, 44.0, 70.0, 70.0, 70.0, 88.0) to VoxelIcons.GOLD.h,
                ),
            ),
            // A breaking wave with a foam lip.
            "water" to listOf(
                Part(
                    curve(
                        0.0, 100.0, 0.0, 100.0, 0.0, 70.0, 12.0, 34.0, 36.0, 8.0, 64.0, 2.0, 88.0, 14.0, 100.0, 40.0, 94.0, 58.0, 94.0, 58.0,
                        82.0, 40.0, 64.0, 38.0, 52.0, 54.0, 58.0, 74.0, 78.0, 82.0, 100.0, 80.0, 100.0, 80.0, 100.0, 100.0, 100.0, 100.0,
                    ),
                    SKY, any(poly(60.0, 0.0, 100.0, 0.0, 100.0, 62.0, 84.0, 62.0, 80.0, 26.0), { x, y -> x > 60 && y in 70.0..87.0 }) to Color.White,
                ),
            ),
            "electric" to listOf(Part(poly(30.0, 0.0, 78.0, 0.0, 60.0, 34.0, 92.0, 34.0, 30.0, 100.0, 44.0, 56.0, 10.0, 56.0), VoxelIcons.GOLD)),
            // A seedling with two leaves.
            "grass" to listOf(
                Part(oval(50.0, 100.0, 34.0, 14.0), VoxelIcons.BROWN),
                Part(any(
                    line(11.0, 50.0, 88.0, 50.0, 50.0),
                    curve(52.0, 62.0, 52.0, 62.0, 30.0, 60.0, 8.0, 44.0, 0.0, 16.0, 0.0, 16.0, 28.0, 16.0, 46.0, 34.0),
                    curve(48.0, 54.0, 48.0, 54.0, 52.0, 26.0, 70.0, 6.0, 100.0, 0.0, 100.0, 0.0, 98.0, 28.0, 80.0, 48.0),
                ), LEAF),
            ),
            // A six-armed snowflake.
            "ice" to listOf(
                Part({ x, y ->
                    (0 until 6).any { k ->
                        // Turn the pixel onto the arm that points straight up.
                        val c = cos(k * PI / 3); val s = sin(k * PI / 3)
                        val u = (x - 50) * c + (y - 50) * s; val v = (y - 50) * c - (x - 50) * s
                        StatusArt.segDist(u, v, 0.0, 0.0, 0.0, -50.0) <= 5.0 || StatusArt.segDist(kotlin.math.abs(u), v, 0.0, -30.0, 11.0, -41.0) <= 3.8
                    }
                }, FROST),
            ),
            // A boxing glove.
            "fighting" to listOf(
                Part(poly(38.0, 70.0, 80.0, 70.0, 80.0, 100.0, 38.0, 100.0), VoxelIcons.CREAM),
                Part(curve(44.0, 4.0, 68.0, 0.0, 92.0, 10.0, 100.0, 36.0, 92.0, 62.0, 80.0, 78.0, 40.0, 78.0, 34.0, 58.0, 32.0, 24.0), VoxelIcons.RED),
                Part(oval(22.0, 48.0, 16.0, 23.0, -20.0), VoxelIcons.RED),
            ),
            // A flask of bubbling venom.
            "poison" to listOf(
                Part(
                    poly(28.0, 0.0, 72.0, 0.0, 72.0, 13.0, 64.0, 13.0, 64.0, 38.0, 98.0, 90.0, 90.0, 100.0, 10.0, 100.0, 2.0, 90.0, 36.0, 38.0, 36.0, 13.0, 28.0, 13.0),
                    FOAM,
                    any(oval(40.0, 76.0, 7.0, 7.0), oval(62.0, 84.0, 5.0, 5.0)) to VENOM.h,
                    poly(30.0, 58.0, 70.0, 58.0, 92.0, 92.0, 8.0, 92.0) to VENOM.l,
                ),
            ),
            // A cut slab of earth: sand on top, soil down its sides.
            "ground" to listOf(
                Part(
                    poly(50.0, 12.0, 100.0, 38.0, 100.0, 70.0, 50.0, 96.0, 0.0, 70.0, 0.0, 38.0), VoxelIcons.BROWN,
                    poly(50.0, 12.0, 100.0, 38.0, 50.0, 64.0, 0.0, 38.0) to SAND.h,
                    poly(0.0, 38.0, 50.0, 64.0, 50.0, 76.0, 38.0, 78.0, 26.0, 62.0, 12.0, 60.0, 0.0, 50.0) to SAND.m,
                    poly(100.0, 38.0, 50.0, 64.0, 50.0, 76.0, 62.0, 70.0, 76.0, 70.0, 86.0, 56.0, 100.0, 50.0) to SAND.l,
                    poly(50.0, 70.0, 100.0, 44.0, 100.0, 70.0, 50.0, 96.0) to VoxelIcons.BROWN.l,
                ),
            ),
            // A feather, its edge split in two places.
            "flying" to listOf(
                Part(line(8.0, 3.0, 97.0, 40.0, 60.0), SAND),
                Part(
                    curve(
                        100.0, 0.0, 100.0, 0.0, 100.0, 22.0, 90.0, 42.0, 90.0, 42.0, 70.0, 46.0, 70.0, 46.0, 82.0, 54.0, 82.0, 54.0, 66.0, 70.0, 66.0, 70.0,
                        46.0, 68.0, 46.0, 68.0, 56.0, 77.0, 56.0, 77.0, 40.0, 84.0, 18.0, 82.0, 18.0, 82.0, 15.0, 56.0, 34.0, 26.0, 66.0, 5.0,
                    ),
                    FOAM, line(5.0, 18.0, 82.0, 84.0, 16.0) to FOAM.l,
                ),
            ),
            // A crystal ball on its stand.
            "psychic" to listOf(
                Part(oval(50.0, 38.0, 37.0, 38.0), ORB, oval(34.0, 23.0, 8.0, 5.5, -40.0) to Color.White, star(4, 57.0, 43.0, 20.0, 6.0) to VoxelIcons.CRT),
                Part(poly(22.0, 70.0, 78.0, 70.0, 84.0, 82.0, 100.0, 86.0, 100.0, 100.0, 0.0, 100.0, 0.0, 86.0, 16.0, 82.0), VoxelIcons.GOLD),
            ),
            // A butterfly.
            "bug" to listOf(
                Part(both(any(
                    curve(54.0, 48.0, 54.0, 48.0, 64.0, 18.0, 84.0, 4.0, 100.0, 12.0, 99.0, 38.0, 82.0, 52.0),
                    curve(54.0, 54.0, 54.0, 54.0, 82.0, 58.0, 92.0, 74.0, 84.0, 96.0, 66.0, 94.0, 56.0, 76.0),
                )), LIME, both(any(oval(83.0, 25.0, 7.0, 8.0), oval(76.0, 78.0, 6.0, 6.0))) to VoxelIcons.ORANGE.m),
                Part(any(line(11.0, 50.0, 26.0, 50.0, 86.0), both(line(5.0, 50.0, 26.0, 62.0, 4.0))), VoxelIcons.BROWN),
            ),
            // A cracked boulder and a stone.
            "rock" to listOf(
                Part(
                    poly(16.0, 56.0, 34.0, 24.0, 64.0, 10.0, 88.0, 30.0, 100.0, 70.0, 94.0, 100.0, 20.0, 100.0), STONE,
                    poly(34.0, 24.0, 64.0, 10.0, 64.0, 42.0, 42.0, 54.0, 16.0, 56.0) to STONE.h,
                    poly(64.0, 42.0, 88.0, 30.0, 100.0, 70.0, 94.0, 100.0, 72.0, 100.0) to STONE.l,
                ),
                Part(poly(0.0, 84.0, 12.0, 66.0, 32.0, 66.0, 44.0, 84.0, 40.0, 100.0, 4.0, 100.0), STONE),
            ),
            // A floating sheet, arms out.
            "ghost" to listOf(
                Part(
                    curve(
                        50.0, 0.0, 76.0, 10.0, 84.0, 34.0, 100.0, 42.0, 98.0, 56.0, 86.0, 60.0, 86.0, 100.0, 86.0, 100.0, 74.0, 84.0, 74.0, 84.0, 62.0, 100.0, 62.0, 100.0,
                        50.0, 84.0, 50.0, 84.0, 38.0, 100.0, 38.0, 100.0, 26.0, 84.0, 26.0, 84.0, 14.0, 100.0, 14.0, 100.0, 14.0, 60.0, 2.0, 56.0, 0.0, 42.0, 16.0, 34.0, 24.0, 10.0,
                    ),
                    SHEET, any(both(oval(37.0, 34.0, 7.0, 10.0)), oval(50.0, 58.0, 7.0, 8.0)) to VoxelIcons.INK,
                ),
            ),
            // A dragon face on: tall horns, a spiked frill, slit eyes and a narrow snout.
            "dragon" to listOf(
                Part(both(curve(44.0, 34.0, 44.0, 34.0, 26.0, 24.0, 22.0, 0.0, 22.0, 0.0, 8.0, 20.0, 20.0, 46.0, 20.0, 46.0)), VoxelIcons.GOLD),
                Part(
                    both(poly(
                        50.0, 8.0, 58.0, 24.0, 74.0, 32.0, 98.0, 28.0, 86.0, 46.0, 100.0, 58.0, 82.0, 62.0, 84.0, 78.0, 68.0, 70.0, 64.0, 92.0, 56.0, 100.0, 49.0, 100.0, 49.0, 8.0,
                    )),
                    SCALE, both(poly(57.0, 58.0, 76.0, 40.0, 74.0, 54.0, 64.0, 60.0)) to VoxelIcons.RED.m, both(oval(57.0, 86.0, 3.5, 4.0)) to VoxelIcons.INK,
                ),
            ),
            // A bat.
            "dark" to listOf(
                Part(
                    both(curve(
                        50.0, 30.0, 58.0, 30.0, 64.0, 12.0, 64.0, 12.0, 68.0, 38.0, 80.0, 28.0, 98.0, 14.0, 98.0, 14.0, 100.0, 44.0, 94.0, 76.0, 94.0, 76.0,
                        82.0, 62.0, 72.0, 80.0, 72.0, 80.0, 62.0, 70.0, 50.0, 94.0, 50.0, 94.0, 48.0, 60.0,
                    )),
                    DUSK, both(oval(58.0, 44.0, 4.0, 4.0)) to VoxelIcons.RED.l,
                ),
            ),
            // An anvil.
            "steel" to listOf(
                Part(
                    poly(
                        0.0, 20.0, 26.0, 8.0, 100.0, 8.0, 100.0, 34.0, 76.0, 40.0, 66.0, 52.0, 66.0, 66.0, 88.0, 78.0, 88.0, 100.0,
                        16.0, 100.0, 16.0, 78.0, 38.0, 66.0, 38.0, 52.0, 28.0, 42.0, 10.0, 36.0,
                    ),
                    VoxelIcons.STEEL,
                ),
            ),
            // A star-tipped wand.
            "fairy" to listOf(
                Part(line(11.0, 5.0, 97.0, 56.0, 46.0), VoxelIcons.CREAM),
                Part(star(5, 62.0, 37.0, 40.0, 18.0), VoxelIcons.GOLD),
                Part(star(4, 13.0, 20.0, 15.0, 5.0), FOAM),
            ),
        )
    }

    private fun key(type: String) = type.lowercase().takeIf { it in symbols } ?: "normal"

    /** [type]'s symbol ("Fire" or "fire") painted on the [grid] (16, 24 or 32), as ARGB rows; 0 is clear. An unknown type gets Normal's, like its colours. */
    internal fun paint(type: String, grid: Int): Array<IntArray> {
        val b = StatusArt.Box(grid)
        fun Shape.onGrid(): (Int, Int) -> Boolean = { x, y -> this((x - b.x0 + 0.5) / b.w * 100, (y - b.y0 + 0.5) / b.h * 100) }
        val layers = symbols.getValue(key(type)).map { p ->
            val marks = p.marks.map { (s, c) -> s.onGrid() to c }
            StatusArt.Layer(p.shape.onGrid(), p.ramp) { x, y -> marks.firstOrNull { it.first(x, y) }?.second }
        }
        val rows = StatusArt.paint(grid, layers)
        return Array(grid) { y -> IntArray(grid) { x -> rows[y][x]?.toArgb() ?: 0 } }
    }

    /** [art] with every pixel [k] x [k], row after row. */
    internal fun enlarged(art: Array<IntArray>, k: Int): IntArray {
        val side = art.size * k
        return IntArray(side * side) { i -> art[i / side / k][i % side / k] }
    }

    private val bitmaps = ConcurrentHashMap<Triple<String, Int, Int>, ImageBitmap>()

    /** [type]'s symbol on [grid] at [k] device pixels per art pixel: painted once, then shared by every chip. */
    internal fun bitmap(type: String, grid: Int, k: Int): ImageBitmap = bitmaps.getOrPut(Triple(key(type), grid, k)) {
        Bitmap.createBitmap(enlarged(paint(type, grid), k), grid * k, grid * k, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** Paints the 18 symbols for boxes of [sizesDp] ahead of their first use. Slow (it paints them all): call it off the main thread. */
    fun warm(density: Float, sizesDp: List<Float>) = sizesDp.map { fit(it, density) }.distinct().forEach { (grid, k) ->
        ALL_TYPES.forEach { bitmap(it, grid, k).prepareToDraw() }
    }

    /** The grid and whole-number scale that draw biggest within 15% over [targetDp] (none over it with [inBox]); the finer grid on a tie, the 16 grid when none fits. */
    internal fun fit(targetDp: Float, density: Float, inBox: Boolean = false): Pair<Int, Int> {
        val max = (targetDp * density * if (inBox) 1f else 1.15f).toInt()
        return listOf(32, 24, 16).filter { it <= max }.maxByOrNull { max / it * it }?.let { it to max / it } ?: (16 to 1)
    }
}

/** The size to ask [TypeIcon] for where the design has a 32dp symbol (a set's move rows): it draws at 30 to 32dp. Asking for 32 draws about 36. */
val TYPE_ICON_32 = 28.dp

/** The side a [TypeIcon] draws at, and takes up, for a [size] box on this screen. */
@Composable
internal fun typeIconSide(size: Dp, inBox: Boolean = false): Dp {
    val density = LocalDensity.current
    return remember(size, density, inBox) { TypeIcons.fit(size.value, density.density, inBox).let { (grid, k) -> with(density) { (grid * k).toDp() } } }
}

/**
 * [type]'s symbol at a whole-number scale close to [size] (see [TypeIcons.fit]), pixel for pixel: one shared bitmap, never
 * filtered, and never squeezed by its parent. Decorative: the type's name must be shown or spoken beside it.
 * UI audit A3: a long press shows the type's name in a small tip ([TypeNameTip]); a short tap still goes to the parent.
 * [nameOnLongPress] false leaves it out where the name is already written beside the symbol (a full type chip).
 * [inBox]: never bigger than [size].
 */
@Composable
fun TypeIcon(type: String, modifier: Modifier = Modifier, size: Dp = Dense.glyph, nameOnLongPress: Boolean = true, inBox: Boolean = false) {
    val density = LocalDensity.current.density
    val art = remember(type, size, density, inBox) { TypeIcons.fit(size.value, density, inBox).let { (grid, k) -> TypeIcons.bitmap(type, grid, k) } }
    val px = IntSize(art.width, art.height)
    val draw = Modifier.drawBehind { drawImage(art, dstSize = px, filterQuality = FilterQuality.None) }
    if (!nameOnLongPress) {
        Spacer(modifier.requiredSize(typeIconSide(size, inBox)).then(draw))
        return
    }
    var tip by remember { mutableStateOf(false) }
    val fire = rememberFeedback()
    // One node either way: the tip's popup is a child of the icon's own box, so layouts that count their children are unchanged.
    Box(modifier.requiredSize(typeIconSide(size, inBox)).longPressReveal { fire(Feedback.LongPress); tip = true }.then(draw)) {
        if (tip) TypeNameTip(type) { tip = false }
    }
}
