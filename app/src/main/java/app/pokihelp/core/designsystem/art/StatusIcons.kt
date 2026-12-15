package app.pokihelp.core.designsystem.art

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.domain.damage.Status
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * HD 2.5D glyphs for the six statuses and Healthy, on the 32 grid, in the [StatusArt] style: a lit face extruded down-right into a
 * darker side and ringed in ink. They carry their own colours: draw them with [StatusIcon] (never tinted). Each status has
 * a fixed [color] and [word]; always show the word next to the glyph. J0 draws simple, correct shapes; J6 refines them.
 */
object StatusIcons {
    private val ICE = VoxelIcons.Ramp(Color(0xFFD8F6FF), Color(0xFF7FD6F5), Color(0xFF3A9CC4))
    private val SLEEP = VoxelIcons.Ramp(Color(0xFFC4C8FF), Color(0xFF8A90EC), Color(0xFF555BB8))
    private val TOXIC = VoxelIcons.Ramp(Color(0xFFF5B3E6), Color(0xFFD14CB0), Color(0xFF8F2A73))

    private const val N = PixelArt.ICON_GRID
    private val b = StatusArt.Box(N)

    private fun icon(name: String, vararg layers: StatusArt.Layer): ImageVector =
        VoxelArt.fromColours("status-$name-hd", StatusArt.paint(N, layers.toList()))

    /** A drop: a round bottom of radius [r] centred ([cx], [cy]) under a point at [tipY]. */
    private fun drop(cx: Double, cy: Double, r: Double, tipY: Double): (Int, Int) -> Boolean = { x, y ->
        hypot(x - cx, y - cy) <= r || (y in tipY.toInt()..cy.toInt() && abs(x - cx) <= r * ((y - tipY) / (cy - tipY)).pow(1.3))
    }

    /** Burned: an orange flame leaning left with a gold inner tongue. */
    val burn: ImageVector by lazy {
        val w = b.w - 2.0
        val flame = { x: Int, y: Int ->
            val t = (y - b.y0 + 0.5) / b.h // 0 at the tip, 1 at the base
            val k = 0.66
            val half = if (t <= k) w / 2 * (t / k).pow(1.3) else w / 2 * sqrt(1 - ((t - k) / (1 - k)).pow(2)) // pointed tip
            val cx = b.cx - 4.0 * (1 - minOf(t / k, 1.0)).pow(2)
            val lt = (y - b.y0 - b.h * 0.18) / (b.h * 0.36) // a lick: a point at the top right widening into the flank
            val lick = lt > 0 && lt <= 1 && abs(x - (b.x1 - 2.0 - 2.5 * lt)) <= 2.6 * lt
            abs(x - cx) <= half || lick
        }
        val tongue = { x: Int, y: Int ->
            val tt = (y - b.y0 - b.h * 0.42) / (b.h * 0.5)
            tt > 0 && tt <= 1 && abs(x - b.cx) <= 4.2 * sin(PI * tt.pow(1.5))
        }
        icon("burn", StatusArt.Layer(flame, VoxelIcons.ORANGE, detail = { x, y -> if (tongue(x, y)) VoxelIcons.GOLD.h else null }))
    }

    /** Poisoned: a purple drop with a cream glint. */
    val poison: ImageVector by lazy {
        val r = b.w * 0.36
        val cy = b.y1 - r
        icon("poison", StatusArt.Layer(drop(b.cx, cy, r, b.y0.toDouble()), VoxelIcons.PURPLE, detail = { x, y ->
            if (hypot(x - (b.cx - r * 0.45), y - (cy - r * 0.25)) <= 1.6) VoxelIcons.CRT else null
        }))
    }

    /** Badly poisoned: two magenta drops, a smaller one behind at the top right (doubled, like the ×4 marks). */
    val toxic: ImageVector by lazy {
        val r = b.w * 0.27
        val back = drop(b.x1 - r - 0.5, b.y0 + b.h * 0.52 - r, r * 0.85, b.y0.toDouble())
        val front = drop(b.x0 + r + 2.5, b.y1 - r, r, b.y0 + b.h * 0.25)
        icon("toxic", StatusArt.Layer(back, TOXIC), StatusArt.Layer(front, TOXIC))
    }

    /** Paralyzed: a gold lightning bolt. */
    val paralysis: ImageVector by lazy {
        val sx = (b.w - 1) / 27.0; val sy = (b.h - 1) / 27.0
        val pts = listOf(16.0 to 0.0, 4.0 to 15.0, 12.0 to 15.0, 8.0 to 27.0, 24.0 to 11.0, 15.5 to 11.0, 21.0 to 0.0)
            .map { (x, y) -> b.x0 + x * sx to b.y0 + y * sy }
        icon("paralysis", StatusArt.Layer({ x, y -> PixelIconsHd.inPolygon(pts, x.toDouble(), y.toDouble()) }, VoxelIcons.GOLD))
    }

    /** Asleep: a lavender crescent moon. */
    val sleep: ImageVector by lazy {
        val cy = (b.y0 + b.y1) / 2.0
        val r = b.h / 2.0 - 0.3
        icon("sleep", StatusArt.Layer({ x, y ->
            hypot(x - b.cx, y - cy) <= r && hypot(x - (b.cx + r * 0.55), y - (cy - r * 0.35)) > r * 0.78
        }, SLEEP))
    }

    /** Frozen: an ice-blue six-armed snowflake with a bar near each tip. */
    val freeze: ImageVector by lazy {
        val cy = (b.y0 + b.y1) / 2.0
        val r = b.h / 2.0 - 0.5
        val flake = { x: Int, y: Int ->
            val dx = x - b.cx; val dy = y - cy
            val d = hypot(dx, dy)
            // Angle to the nearest arm (arms every 60° from straight up).
            val a = ((atan2(dx, -dy) % (PI / 3)) + PI / 3) % (PI / 3)
            val off = minOf(a, PI / 3 - a)
            val arm = d <= r && d * sin(off) <= 1.4
            // A small cross-bar near each arm's tip.
            val bar = d * cos(off) in r * 0.62..r * 0.74 && d * sin(off) <= 3.2
            d <= 2.6 || arm || bar
        }
        icon("freeze", StatusArt.Layer(flake, ICE))
    }

    /** Healthy: a green heart, two round lobes over a point, with a cream glint on the left lobe. */
    val healthy: ImageVector by lazy {
        val r = b.w / 4.0
        val cy = b.y0 + r
        val heart = { x: Int, y: Int ->
            val lobe = hypot(x - (b.cx - r), y - cy) <= r || hypot(x - (b.cx + r), y - cy) <= r
            val t = (y - cy) / (b.y1 + 0.5 - cy) // 0 at the lobes' centres, 1 at the point
            lobe || (t in 0.0..1.0 && abs(x - b.cx) <= b.w / 2.0 * (1 - t).pow(0.8))
        }
        icon("healthy", StatusArt.Layer(heart, VoxelIcons.GREEN, detail = { x, y ->
            if (hypot(x - (b.cx - r * 1.35), y - (cy - r * 0.3)) <= 1.6) VoxelIcons.CRT else null
        }))
    }

    /** The glyph for [status]: the heart for [Status.NONE]. */
    fun of(status: Status): ImageVector = when (status) {
        Status.NONE -> healthy
        Status.BURN -> burn
        Status.POISON -> poison
        Status.TOXIC -> toxic
        Status.PARALYSIS -> paralysis
        Status.SLEEP -> sleep
        Status.FREEZE -> freeze
    }

    /** The status's fixed colour (its glyph's face colour), for an accent stripe or dot; never the only signal. */
    fun color(status: Status): Color = when (status) {
        Status.NONE -> VoxelIcons.GREEN.m
        Status.BURN -> VoxelIcons.ORANGE.m
        Status.POISON -> VoxelIcons.PURPLE.m
        Status.TOXIC -> TOXIC.m
        Status.PARALYSIS -> VoxelIcons.GOLD.m
        Status.SLEEP -> SLEEP.m
        Status.FREEZE -> ICE.m
    }

    /** The status's fixed word: "Burned", "Poisoned", "Badly poisoned", "Paralyzed", "Asleep", "Frozen" ("Healthy" for NONE). */
    fun word(status: Status): String = status.label

    /** Every glyph by status, for previews and tests. */
    val all: Map<Status, ImageVector> by lazy { Status.entries.associateWith(::of) }
}

/**
 * [status]'s glyph at the nearest whole-number scale of its 32 grid for [size] (as [PixelIcon] draws glyphs), untinted.
 * Decorative unless [contentDescription] is set; pair it with [StatusIcons.word].
 */
@Composable
fun StatusIcon(status: Status, modifier: Modifier = Modifier, size: Dp = Dense.glyphButton, contentDescription: String? = null) {
    val art = StatusIcons.of(status)
    val density = LocalDensity.current
    val side = with(density) { (PixelArt.nearestScale(PixelArt.ICON_GRID, size.value, density.density) * PixelArt.ICON_GRID).toDp() }
    Box(
        modifier.size(size).then(
            if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription; role = Role.Image } else Modifier,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Image(rememberVectorPainter(art), null, Modifier.requiredSize(side))
    }
}
